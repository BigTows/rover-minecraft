// The same as ../../../behavior/scripts/main.js, for Minecraft 1.21.0 with @minecraft/server 1.11.0.
// That API cannot tame a rover, does not report an opened trunk or a playing jukebox, and knows nothing about waterlogging.
import { BlockPermutation, system, WeatherType, world } from '@minecraft/server'

const ROVER = 'rover:rover'
const JUKEBOX_RANGE = 3.46
const DIMENSIONS = ['overworld', 'nether', 'the_end']

/** @param {import('@minecraft/server').Vector3} a
 * @param {import('@minecraft/server').Vector3} b */
function distance(a, b) {
  return Math.hypot(a.x - b.x, a.y - b.y, a.z - b.z)
}

// --- new rover -------------------------------------------------------------------------------

world.afterEvents.entitySpawn.subscribe(({ entity, cause }) => {
  if (cause !== 'Spawned' || !entity.isValid() || entity.typeId !== ROVER) return
  const [player] = entity.dimension.getPlayers({ location: entity.location, maxDistance: 8, closest: 1 })
  player?.onScreenDisplay.setActionBar({ translate: 'message.rover.tame' })
})

// --- trunk -----------------------------------------------------------------------------------

// While the owner next to the rover has any container open, its entity_sensor repeats this event.
const TRUNK_EVENT = 'rover:owner_has_container_open'
const TRUNK_REACH = 8
const TRUNK_SILENCE = 15

/** Rover id to the last tick of the event. Empty after a restart, so a trunk left open gets shut. */
const trunkSeen = new Map()

/** Tells the trunk from a chest nearby: the player has to look at the rover, with no block in between.
 * @param {import('@minecraft/server').Player} player
 * @param {import('@minecraft/server').Entity} rover */
function looksAt(player, rover) {
  const hit = player.getEntitiesFromViewDirection({ maxDistance: TRUNK_REACH }).find(({ entity }) => entity.id === rover.id)
  if (!hit) return false
  const wall = player.getBlockFromViewDirection({ maxDistance: TRUNK_REACH })
  if (!wall) return true
  const { block, faceLocation } = wall
  const at = { x: block.x + faceLocation.x, y: block.y + faceLocation.y, z: block.z + faceLocation.z }
  return distance(at, player.getHeadLocation()) > hit.distance
}

world.afterEvents.dataDrivenEntityTrigger.subscribe(
  ({ entity: rover }) => {
    if (!rover.isValid()) return
    if (!rover.getProperty('rover:trunk_open')) {
      const near = rover.dimension.getPlayers({ location: rover.location, maxDistance: TRUNK_REACH })
      if (!near.some((player) => looksAt(player, rover))) return
      rover.setProperty('rover:trunk_open', true)
      rover.triggerEvent('rover:stop_driving')
      rover.dimension.playSound('block.barrel.open', rover.location, { volume: 0.5, pitch: 1.2 })
    }
    trunkSeen.set(rover.id, system.currentTick)
  },
  { entityTypes: [ROVER], eventTypes: [TRUNK_EVENT] }
)

/** @param {import('@minecraft/server').Entity} rover */
function closeTrunk(rover) {
  trunkSeen.delete(rover.id)
  rover.setProperty('rover:trunk_open', false)
  if (!rover.getProperty('rover:sitting')) rover.triggerEvent('rover:resume_driving')
  rover.dimension.playSound('block.barrel.close', rover.location, { volume: 0.5, pitch: 1.2 })
}

/** @param {import('@minecraft/server').Entity} rover */
function isTrunkAbandoned(rover) {
  const seen = trunkSeen.get(rover.id)
  return seen === undefined || system.currentTick - seen > TRUNK_SILENCE
}

// --- sitting ---------------------------------------------------------------------------------

/** Rovers that drive away because they were hit, not because they were told to. */
const scared = new Set()

world.afterEvents.dataDrivenEntityTrigger.subscribe(
  ({ entity, eventId }) => {
    if (scared.delete(entity.id) || !entity.isValid()) return
    const near = entity.dimension.getPlayers({ location: entity.location, maxDistance: TRUNK_REACH })
    const player = near.filter((candidate) => candidate.isSneaking)
      .sort((a, b) => distance(a.location, entity.location) - distance(b.location, entity.location))[0]
    player?.onScreenDisplay.setActionBar({ translate: eventId === 'rover:sit' ? 'message.rover.stay' : 'message.rover.follow' })
  },
  { entityTypes: [ROVER], eventTypes: ['rover:sit', 'rover:follow'] }
)

/** A hit rover drives away even if it was told to wait. */
world.afterEvents.entityHurt.subscribe(
  ({ hurtEntity, damageSource }) => {
    if (damageSource.damagingEntity?.typeId === 'minecraft:player') return // does no damage, see damage_sensor
    if (!hurtEntity.isValid() || !hurtEntity.getProperty('rover:sitting')) return
    scared.add(hurtEntity.id)
    hurtEntity.triggerEvent('rover:follow')
  },
  { entityTypes: [ROVER] }
)

// --- garland ---------------------------------------------------------------------------------

/** New Year decorations, December 17 to January 10; the same days as in RoverSeason.java. */
function isGarlandTime(now = new Date()) {
  const day = (now.getMonth() + 1) * 100 + now.getDate()
  return day >= 1217 || day <= 110
}

// --- light in the dark -----------------------------------------------------------------------

// An invisible light block follows the rover. Its place is saved with the rover, so a light left in
// an unloaded chunk is found again. Only air is replaced: this API cannot put the water back.
const LIGHT_PLACE = 'rover:light'
const LIGHT_DIMENSION = 'rover:light_dimension'

/** Later versions have a separate block for every level. */
function lightBlock() {
  try {
    return BlockPermutation.resolve('minecraft:light_block', { block_light_level: 12 })
  } catch {
    return BlockPermutation.resolve('minecraft:light_block_12')
  }
}

/** @param {import('@minecraft/server').Block | undefined} block */
function isLight(block) {
  return block?.typeId.startsWith('minecraft:light_block') === true
}

/** Undefined if the chunk is not loaded or the place is outside the world.
 * @param {import('@minecraft/server').Dimension} dimension
 * @param {import('@minecraft/server').Vector3} place */
function blockAt(dimension, place) {
  try {
    return dimension.getBlock(place)
  } catch {
    return undefined
  }
}

/** @param {import('@minecraft/server').Block | undefined} block */
function clearLight(block) {
  if (block && isLight(block)) block.setType('minecraft:air')
}

/** Where the light of this rover is now.
 * @param {import('@minecraft/server').Entity} rover */
function savedLight(rover) {
  const place = rover.getDynamicProperty(LIGHT_PLACE)
  const dimension = rover.getDynamicProperty(LIGHT_DIMENSION)
  return typeof place === 'object' && typeof dimension === 'string' ? { place, dimension } : undefined
}

/** @param {import('@minecraft/server').Entity} rover */
function updateLight(rover, shining = true) {
  const saved = savedLight(rover)
  const old = saved && blockAt(world.getDimension(saved.dimension), saved.place)
  if (!shining) {
    if (!saved) return
    clearLight(old)
    rover.setDynamicProperty(LIGHT_PLACE)
    rover.setDynamicProperty(LIGHT_DIMENSION)
    return
  }
  const { x, y, z } = rover.location
  const feet = { x: Math.floor(x), y: Math.floor(y + 0.01), z: Math.floor(z) }
  for (const place of [feet, { ...feet, y: feet.y + 1 }]) {
    const block = blockAt(rover.dimension, place)
    if (!block) continue
    const same = saved?.dimension === rover.dimension.id && distance(saved.place, place) === 0
    if (same && isLight(block)) return
    if (!block.isAir) continue
    block.setPermutation(lightBlock())
    rover.setDynamicProperty(LIGHT_PLACE, place)
    rover.setDynamicProperty(LIGHT_DIMENSION, rover.dimension.id)
    // After the new one is there, so that it does not go dark in between.
    if (!same) clearLight(old)
    return
  }
  updateLight(rover, false)
}

// Scripts cannot ask for the weather, only hear about changes, so a thunderstorm is remembered in the world.
const STORM = 'rover:storm'

world.afterEvents.weatherChange.subscribe(({ dimension, newWeather }) => {
  if (dimension.replace('minecraft:', '') === 'overworld') world.setDynamicProperty(STORM, newWeather === WeatherType.Thunder)
})

/** At night and in a thunderstorm, the same as in Java.
 * @param {import('@minecraft/server').Dimension} dimension */
function isDark({ id }) {
  if (id !== 'minecraft:overworld') return false
  const time = world.getTimeOfDay()
  return (time >= 13000 && time < 23000) || world.getDynamicProperty(STORM) === true
}

/** Dead rovers stay for a moment, but they do not shine. */
const dead = new Set()

world.afterEvents.entityDie.subscribe(
  ({ deadEntity }) => {
    dead.add(deadEntity.id)
    if (deadEntity.isValid()) updateLight(deadEntity, false)
  },
  { entityTypes: [ROVER] }
)

world.beforeEvents.entityRemove.subscribe(({ removedEntity }) => {
  if (removedEntity.typeId !== ROVER) return
  dead.delete(removedEntity.id)
  trunkSeen.delete(removedEntity.id)
  const saved = savedLight(removedEntity)
  if (saved) system.run(() => clearLight(blockAt(world.getDimension(saved.dimension), saved.place)))
})

system.runInterval(() => {
  for (const name of DIMENSIONS) {
    const dimension = world.getDimension(name)
    const dark = isDark(dimension)
    for (const rover of dimension.getEntities({ type: ROVER })) {
      if (!dead.has(rover.id)) updateLight(rover, dark)
    }
  }
}, 4)

// --- dancing ---------------------------------------------------------------------------------

/** Length of the records in seconds.
 * @type {Record<string, number>} */
const RECORDS = {
  13: 178, cat: 185, blocks: 345, chirp: 185, far: 174, mall: 197, mellohi: 96, stal: 150, strad: 188, ward: 251,
  11: 71, wait: 238, otherside: 195, 5: 178, pigstep: 149, relic: 218, creator: 176, creator_music_box: 73, precipice: 299
}
const RECORD = 'minecraft:music_disc_'

/** Jukeboxes a player has put a record into. They are forgotten after a restart, when the music stops too.
 * @type {Map<string, { dimension: string, place: import('@minecraft/server').Vector3, until: number }>} */
const jukeboxes = new Map()

world.beforeEvents.itemUseOn.subscribe(({ block, itemStack, source }) => {
  if (block.typeId !== 'minecraft:jukebox' || source.isSneaking) return
  const { x, y, z } = block.location
  const dimension = block.dimension.id
  const key = [dimension, x, y, z].join()
  if (jukeboxes.delete(key)) return // a click takes the record out
  if (!itemStack?.typeId.startsWith(RECORD)) return
  const seconds = RECORDS[itemStack.typeId.slice(RECORD.length)] ?? 180
  jukeboxes.set(key, { dimension, place: { x: x + 0.5, y: y + 0.5, z: z + 0.5 }, until: system.currentTick + seconds * 20 })
})

// A click with an empty hand is not reported, but the record pops out.
world.afterEvents.entitySpawn.subscribe(({ entity }) => {
  if (jukeboxes.size === 0 || !entity.isValid() || entity.typeId !== 'minecraft:item') return
  const item = /** @type {import('@minecraft/server').EntityItemComponent | undefined} */ (entity.getComponent('minecraft:item'))
  if (!item?.itemStack.typeId.startsWith(RECORD)) return
  for (const [key, { dimension, place }] of jukeboxes) {
    if (dimension === entity.dimension.id && distance(place, entity.location) < 1.5) jukeboxes.delete(key)
  }
})

/** @param {import('@minecraft/server').Entity} rover */
function hearsMusic(rover) {
  for (const { dimension, place, until } of jukeboxes.values()) {
    if (until > system.currentTick && dimension === rover.dimension.id && distance(place, rover.location) < JUKEBOX_RANGE) {
      if (blockAt(rover.dimension, place)?.typeId === 'minecraft:jukebox') return true
    }
  }
  return false
}

system.runInterval(() => {
  const garland = isGarlandTime()
  for (const name of DIMENSIONS) {
    for (const rover of world.getDimension(name).getEntities({ type: ROVER })) {
      if (rover.getProperty('rover:garland') !== garland) rover.setProperty('rover:garland', garland)
      if (rover.getProperty('rover:trunk_open') && isTrunkAbandoned(rover)) closeTrunk(rover)
      const dancing = hearsMusic(rover)
      if (rover.getProperty('rover:dancing') !== dancing) rover.setProperty('rover:dancing', dancing)
    }
  }
}, 10)
