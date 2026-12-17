// What entity JSON cannot do: the lid, dancing, the garland, the light, hints, and a rover that is yours as soon as you put it down.
// The numbers repeat RoverTuning.java.
import { BlockVolume, GameMode, system, WeatherType, world } from '@minecraft/server'

const ROVER = 'rover:rover'
const JUKEBOX_RANGE = 3.46
const DIMENSIONS = ['overworld', 'nether', 'the_end']

// --- crafted rover ---------------------------------------------------------------------------

/** @param {import('@minecraft/server').ItemComponentUseOnEvent} event */
function placeRover({ block, blockFace, itemStack, source }) {
  const { x, y, z } = block.location
  const side = { Up: [0, 1, 0], Down: [0, -1, 0], North: [0, 0, -1], South: [0, 0, 1], West: [-1, 0, 0], East: [1, 0, 0] }[blockFace]
  const rover = block.dimension.spawnEntity(ROVER, { x: x + side[0] + 0.5, y: y + side[1], z: z + side[2] + 0.5 })
  const player = world.getAllPlayers().find((candidate) => candidate.id === source.id)
  if (!player) return
  rover.setRotation({ x: 0, y: player.getRotation().y + 180 })
  rover.getComponent('minecraft:tameable')?.tame(player)
  system.run(() => {
    if (rover.isValid && !rover.hasComponent('minecraft:is_tamed')) rover.triggerEvent('rover:on_tame')
  })
  if (player.getGameMode() === GameMode.Creative) return
  const hand = player.getComponent('minecraft:inventory')?.container
  if (hand?.getItem(player.selectedSlotIndex)?.typeId === itemStack.typeId) hand.setItem(player.selectedSlotIndex)
}

system.beforeEvents.startup.subscribe(({ itemComponentRegistry }) => {
  itemComponentRegistry.registerCustomComponent('rover:place_rover', { onUseOn: placeRover })
})

// --- trunk -----------------------------------------------------------------------------------

/** Rover id to the player looking into its trunk. Empty after a restart, so a trunk left open gets shut. */
const viewers = new Map()
const TRUNK_REACH = 8

world.afterEvents.entityContainerOpened.subscribe(({ entity, openSource }) => {
  if (entity.typeId !== ROVER) return
  viewers.set(entity.id, openSource.entity)
  entity.setProperty('rover:trunk_open', true)
  entity.triggerEvent('rover:stop_driving')
  entity.dimension.playSound('block.barrel.open', entity.location, { volume: 0.5, pitch: 1.2 })
})

world.afterEvents.entityContainerClosed.subscribe(({ entity }) => {
  if (entity.isValid && entity.typeId === ROVER) closeTrunk(entity)
})

/** @param {import('@minecraft/server').Entity} rover */
function closeTrunk(rover) {
  viewers.delete(rover.id)
  rover.setProperty('rover:trunk_open', false)
  if (!rover.getProperty('rover:sitting')) rover.triggerEvent('rover:resume_driving')
  rover.dimension.playSound('block.barrel.close', rover.location, { volume: 0.5, pitch: 1.2 })
}

/** The game does not report a closed trunk when the player leaves the world.
 * @param {import('@minecraft/server').Entity} rover */
function isTrunkAbandoned(rover) {
  const viewer = viewers.get(rover.id)
  if (!viewer?.isValid || viewer.dimension.id !== rover.dimension.id) return true
  const [a, b] = [viewer.location, rover.location]
  return Math.hypot(a.x - b.x, a.y - b.y, a.z - b.z) > TRUNK_REACH
}

// --- sitting ---------------------------------------------------------------------------------

/** Rovers told to sit or to go, with the tick it happened: the event itself does not name the player. */
const ordered = new Map()

world.afterEvents.dataDrivenEntityTrigger.subscribe(
  ({ entity }) => ordered.set(entity.id, system.currentTick),
  { entityTypes: [ROVER], eventTypes: ['rover:sit', 'rover:follow'] }
)

world.afterEvents.playerInteractWithEntity.subscribe(({ player, target }) => {
  if (target.typeId !== ROVER) return
  const tick = system.currentTick
  system.runTimeout(() => {
    if (!target.isValid || !player.isValid || !(ordered.get(target.id) >= tick - 1)) return
    ordered.delete(target.id)
    const message = target.getProperty('rover:sitting') ? 'message.rover.stay' : 'message.rover.follow'
    player.onScreenDisplay.setActionBar({ translate: message })
  }, 2)
})

/** A hit rover drives away even if it was told to wait. */
world.afterEvents.entityHurt.subscribe(
  ({ hurtEntity, damageSource }) => {
    if (damageSource.damagingEntity?.typeId === 'minecraft:player') return // does no damage, see damage_sensor
    if (hurtEntity.isValid && hurtEntity.getProperty('rover:sitting')) hurtEntity.triggerEvent('rover:follow')
  },
  { entityTypes: [ROVER] }
)

// --- garland ---------------------------------------------------------------------------------

/** New Year decorations, December 17 to January 10; the same days as in RoverSeason.java. */
function isGarlandTime(now = new Date()) {
  const day = (now.getMonth() + 1) * 100 + now.getDate()
  return day >= 1217 || day <= 110
}

// --- light in the dark --------------------------------------------------------------------------

// An invisible light block follows the rover, like RoverLight.java. Its place is saved with the rover,
// so a light left in an unloaded chunk is found again.
const LIGHT = 'minecraft:light_block_12'
const LIGHT_PLACE = 'rover:light'
const LIGHT_DIMENSION = 'rover:light_dimension'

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
function isStillWater(block) {
  return block?.typeId === 'minecraft:water' && block.permutation.getState('liquid_depth') === 0
}

/** @param {import('@minecraft/server').Block | undefined} block */
function clearLight(block) {
  if (block?.typeId === LIGHT) block.setType(block.isWaterlogged ? 'minecraft:water' : 'minecraft:air')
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
    const same = saved?.dimension === rover.dimension.id && saved.place.x === place.x && saved.place.y === place.y && saved.place.z === place.z
    if (same && block.typeId === LIGHT) return
    const water = isStillWater(block)
    if (!block.isAir && !water) continue
    block.setType(LIGHT)
    if (water) block.setWaterlogged(true)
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
    if (deadEntity.isValid) updateLight(deadEntity, false)
  },
  { entityTypes: [ROVER] }
)

world.beforeEvents.entityRemove.subscribe(({ removedEntity }) => {
  if (removedEntity.typeId !== ROVER) return
  dead.delete(removedEntity.id)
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

/** @param {import('@minecraft/server').Entity} rover */
function hearsMusic({ dimension, location: { x, y, z } }) {
  const r = JUKEBOX_RANGE
  const around = new BlockVolume({ x: x - r, y: y - r, z: z - r }, { x: x + r, y: y + r, z: z + r })
  for (const at of dimension.getBlocks(around, { includeTypes: ['minecraft:jukebox'] }, true).getBlockLocationIterator()) {
    const near = Math.hypot(at.x + 0.5 - x, at.y + 0.5 - y, at.z + 0.5 - z) < r
    if (near && dimension.getBlock(at)?.getComponent('minecraft:record_player')?.isPlaying()) return true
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
