package org.bigtows.rover.common.client;

import net.minecraft.resources.ResourceLocation;
import org.bigtows.rover.common.RoverContent;
import org.bigtows.rover.common.RoverEntity;
import org.bigtows.rover.core.RoverSeason;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;

/** The usual rover, or the one with a garland around New Year. Both use the same animation file. */
class RoverModel extends DefaultedEntityGeoModel<RoverEntity> {
    private final DefaultedEntityGeoModel<RoverEntity> garland = new DefaultedEntityGeoModel<>(RoverContent.id("rover_garland"));

    RoverModel() {
        super(RoverContent.id("rover"));
    }

    @Override
    public ResourceLocation getModelResource(RoverEntity rover) {
        return RoverSeason.isGarlandTime() ? garland.getModelResource(rover) : super.getModelResource(rover);
    }

    @Override
    public ResourceLocation getTextureResource(RoverEntity rover) {
        return RoverSeason.isGarlandTime() ? garland.getTextureResource(rover) : super.getTextureResource(rover);
    }
}
