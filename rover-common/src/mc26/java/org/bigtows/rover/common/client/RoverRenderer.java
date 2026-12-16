package org.bigtows.rover.common.client;

import org.bigtows.rover.core.RoverTuning;
import org.bigtows.rover.common.RoverEntity;
import org.bigtows.rover.common.RoverContent;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import com.geckolib.model.DefaultedEntityGeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.layer.builtin.AutoGlowingGeoLayer;

public class RoverRenderer<R extends LivingEntityRenderState & GeoRenderState> extends GeoEntityRenderer<RoverEntity, R> {
    public RoverRenderer(EntityRendererProvider.Context context) {
        super(context, new DefaultedEntityGeoModel<>(RoverContent.id("rover")));
        withRenderLayer(new AutoGlowingGeoLayer<>(this));
        withScale(RoverTuning.MODEL_SCALE);
        shadowRadius = 0.55F;
    }
}
