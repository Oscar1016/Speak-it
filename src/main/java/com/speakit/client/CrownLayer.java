package com.speakit.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.speakit.Speakit;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;

public class CrownLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
   private static final ResourceLocation TEXTURE = Speakit.id("textures/entity/crown.png");
   public static volatile UUID wearer;
   private static volatile int wearerId = -1;
   private static ModelPart model;

   public CrownLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
      super(parent);
   }

   public static void tick(Minecraft mc) {
      UUID w = wearer;
      Player p = w != null && mc.level != null ? mc.level.getPlayerByUUID(w) : null;
      wearerId = p == null ? -1 : p.getId();
   }

   private static ModelPart model() {
      if (model == null) {
         MeshDefinition mesh = new MeshDefinition();
         PartDefinition root = mesh.getRoot();
         root.addOrReplaceChild(
            "band",
            CubeListBuilder.create()
               .texOffs(0, 0)
               .addBox(-5.0F, -2.0F, -5.0F, 10.0F, 2.0F, 1.0F)
               .texOffs(0, 0)
               .addBox(-5.0F, -2.0F, 4.0F, 10.0F, 2.0F, 1.0F)
               .texOffs(0, 3)
               .addBox(-5.0F, -2.0F, -4.0F, 1.0F, 2.0F, 8.0F)
               .texOffs(0, 3)
               .addBox(4.0F, -2.0F, -4.0F, 1.0F, 2.0F, 8.0F),
            PartPose.ZERO
         );
         CubeListBuilder points = CubeListBuilder.create();

         for (int x : new int[]{-5, -1, 3}) {
            points.texOffs(0, 14).addBox((float)x, -4.0F, -5.0F, 2.0F, 2.0F, 1.0F);
            points.texOffs(0, 14).addBox((float)x, -4.0F, 4.0F, 2.0F, 2.0F, 1.0F);
         }

         for (int x : new int[]{-5, 4}) {
            points.texOffs(8, 14).addBox((float)x, -4.0F, -1.0F, 1.0F, 2.0F, 2.0F);
         }

         root.addOrReplaceChild("points", points, PartPose.ZERO);
         model = LayerDefinition.create(mesh, 32, 32).bakeRoot();
      }

      return model;
   }

   private static void place(PoseStack pose, boolean helmet) {
      if (helmet) {
         pose.translate(0.0F, -0.5F, 0.0F);
         pose.scale(1.16F, 1.1F, 1.16F);
      } else {
         pose.translate(0.0F, -0.4375F, 0.0F);
      }
   }

   public void render(
      PoseStack pose,
      MultiBufferSource buffers,
      int light,
      AbstractClientPlayer player,
      float limbSwing,
      float limbSwingAmount,
      float partialTick,
      float ageInTicks,
      float netHeadYaw,
      float headPitch
   ) {
      if (wearerId >= 0 && player.getId() == wearerId && !player.isInvisible()) {
         pose.pushPose();
         ((PlayerModel)this.getParentModel()).getHead().translateAndRotate(pose);
         place(pose, !player.getItemBySlot(EquipmentSlot.HEAD).isEmpty());
         model().render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light, OverlayTexture.NO_OVERLAY);
         pose.popPose();
      }
   }
}
