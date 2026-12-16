package org.bigtows.rover.common.client;

import org.bigtows.rover.core.RoverTuning;
import org.bigtows.rover.common.RoverEntity;
import org.bigtows.rover.common.RoverContent;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.base.GeoRenderState;
import software.bernie.geckolib.renderer.layer.builtin.AutoGlowingGeoLayer;

public class RoverRenderer<R extends LivingEntityRenderState & GeoRenderState> extends GeoEntityRenderer<RoverEntity, R> {
    public RoverRenderer(EntityRendererProvider.Context context) {
        super(context, new DefaultedEntityGeoModel<>(RoverContent.id("rover")));
        withRenderLayer(new AutoGlowingGeoLayer<>(this));
        withScale(RoverTuning.MODEL_SCALE);
        shadowRadius = 0.55F;
    }
}
