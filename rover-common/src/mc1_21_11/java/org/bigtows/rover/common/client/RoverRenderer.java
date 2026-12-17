package org.bigtows.rover.common.client;

import org.bigtows.rover.core.RoverTuning;
import org.bigtows.rover.common.RoverEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.base.GeoRenderState;
import software.bernie.geckolib.renderer.layer.builtin.AutoGlowingGeoLayer;

public class RoverRenderer<R extends LivingEntityRenderState & GeoRenderState> extends GeoEntityRenderer<RoverEntity, R> {
    public RoverRenderer(EntityRendererProvider.Context context) {
        super(context, new RoverModel());
        withRenderLayer(new AutoGlowingGeoLayer<>(this));
        withScale(RoverTuning.MODEL_SCALE);
        shadowRadius = 0.55F;
    }
}
