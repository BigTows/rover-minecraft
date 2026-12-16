package org.bigtows.rover.common.client;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import org.bigtows.rover.common.RoverContent;
import org.bigtows.rover.common.RoverEntity;
import org.bigtows.rover.core.RoverTuning;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public class RoverRenderer extends GeoEntityRenderer<RoverEntity> {
    public RoverRenderer(EntityRendererProvider.Context context) {
        super(context, new DefaultedEntityGeoModel<>(RoverContent.id("rover")));
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
        withScale(RoverTuning.MODEL_SCALE);
        shadowRadius = 0.55F;
    }
}
