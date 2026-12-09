package com.jjkfruits.guardian.client;

import com.jjkfruits.JJKFruits;
import com.jjkfruits.guardian.CursedGuardian;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/** Renderer for Yuta's guardian curse: glowing mouth and chest cracks on top of the base texture. */
public class CursedGuardianRenderer extends MobRenderer<CursedGuardian, CursedGuardianRenderState, CursedGuardianModel> {
    public static final Identifier TEXTURE = JJKFruits.id("textures/entity/cursed_guardian.png");
    public static final Identifier GLOW = JJKFruits.id("textures/entity/cursed_guardian_glow.png");
    private static final RenderType GLOW_TYPE = RenderTypes.eyes(GLOW);

    public CursedGuardianRenderer(EntityRendererProvider.Context context) {
        super(context, new CursedGuardianModel(context.bakeLayer(CursedGuardianModel.LAYER)), 1.0F);
        this.addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return GLOW_TYPE;
            }
        });
    }

    @Override
    public CursedGuardianRenderState createRenderState() {
        return new CursedGuardianRenderState();
    }

    @Override
    public Identifier getTextureLocation(CursedGuardianRenderState state) {
        return TEXTURE;
    }
}
