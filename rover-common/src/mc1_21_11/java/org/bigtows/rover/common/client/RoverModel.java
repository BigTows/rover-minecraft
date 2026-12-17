package org.bigtows.rover.common.client;

import net.minecraft.resources.Identifier;
import org.bigtows.rover.common.RoverContent;
import org.bigtows.rover.common.RoverEntity;
import org.bigtows.rover.core.RoverSeason;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.base.GeoRenderState;

/** The usual rover, or the one with a garland around New Year. Both use the same animation file. */
class RoverModel extends DefaultedEntityGeoModel<RoverEntity> {
    private final DefaultedEntityGeoModel<RoverEntity> garland = new DefaultedEntityGeoModel<>(RoverContent.id("rover_garland"));

    RoverModel() {
        super(RoverContent.id("rover"));
    }

    @Override
    public Identifier getModelResource(GeoRenderState state) {
        return RoverSeason.isGarlandTime() ? garland.getModelResource(state) : super.getModelResource(state);
    }

    @Override
    public Identifier getTextureResource(GeoRenderState state) {
        return RoverSeason.isGarlandTime() ? garland.getTextureResource(state) : super.getTextureResource(state);
    }
}
