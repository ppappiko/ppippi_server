package dev.pipi.facilities;
import net.minecraft.world.entity.EntityType;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

/** Draws the raid's hive mobs from their bbmodel (PetModels): idle / walk / work(attack) animations, red hurt flash, fall-over death. */
final class RaidMobRenderer extends EntityRenderer<RaidMobs.Ghoul> {
 final String skin;
 RaidMobRenderer(EntityRendererProvider.Context c,String skin){super(c);this.skin=skin;shadowRadius=skin.equals("void_dragon")||skin.equals("ahamkara")?3f:skin.equals("hive_ogre")||skin.equals("husk_captain")?1.1f:skin.equals("hive_keeper")?1.1f:skin.equals("hive_knight")?.8f:.45f;}
 static void register(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers e){
  e.registerEntityRenderer(EntityType.WARDEN,RaidWardenRenderer::new);
  e.registerEntityRenderer(RaidMobs.RUNNER.get(),c->new RaidMobRenderer(c,"hive_runner"));
  e.registerEntityRenderer(RaidMobs.BOMBER.get(),c->new RaidMobRenderer(c,"hive_bomber"));
  e.registerEntityRenderer(RaidMobs.ACOLYTE.get(),c->new RaidMobRenderer(c,"hive_acolyte"));
  e.registerEntityRenderer(RaidMobs.KNIGHT.get(),c->new RaidMobRenderer(c,"hive_knight"));
  e.registerEntityRenderer(RaidMobs.WIZARD.get(),c->new RaidMobRenderer(c,"hive_wizard"));
  e.registerEntityRenderer(RaidMobs.KEEPER.get(),c->new RaidMobRenderer(c,"hive_keeper"));
  e.registerEntityRenderer(RaidMobs.TENTACLE.get(),c->new RaidMobRenderer(c,"hive_tentacle"));
  e.registerEntityRenderer(RaidMobs.OGRE.get(),c->new RaidMobRenderer(c,"hive_ogre"));
  e.registerEntityRenderer(RaidMobs.SERVANT.get(),c->new RaidMobRenderer(c,"husk_servant"));
  e.registerEntityRenderer(RaidMobs.ARCHER.get(),c->new RaidMobRenderer(c,"husk_archer"));
  e.registerEntityRenderer(RaidMobs.CAPTAIN.get(),c->new RaidMobRenderer(c,"husk_captain"));
  e.registerEntityRenderer(RaidMobs.AHAMKARA.get(),c->new RaidMobRenderer(c,"ahamkara"));
  e.registerEntityRenderer(RaidMobs.VOID_DRAGON.get(),c->new RaidMobRenderer(c,"void_dragon"));
 }
 /** 공허의 드래곤 animations by action number (from 10 up, PipiLife VoidTower.pose()); 0 = idle, 1 = walk. */
 private static final String[] DRAGON={"fly","pass","tail","leap","wing","hop","breath","dive","land","roar","death"};
 /** 아함카라 animations by action number (from 10 up, PipiLife AhamkaraGate); 0 = idle. */
 private static final String[] AHAM={"appear","clawR","clawL","whipR","whipL","breath","stagger","eyehit","retreat","fall","wipe","death","riseR","riseL","swayR","swayL","liftR","liftL","lowerR","lowerL","blast","orb"};
 private static final String[] EYE={"eye_l1_glow","eye_l2_glow","eye_l3_glow","eye_l4_glow","eye_l5_glow","eye_r1_glow","eye_r2_glow","eye_r3_glow","eye_r4_glow","eye_r5_glow"};
 /** 심장런 husks by action number. */
 private static final String[] HUSK={"idle","walk","attack","shoot","rise"};
 @Override public ResourceLocation getTextureLocation(RaidMobs.Ghoul g){var m=PetModels.get(skin);return m!=null?m.texture:ResourceLocation.withDefaultNamespace("textures/misc/white.png");}
 @Override public void render(RaidMobs.Ghoul g,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
  if(skin.equals("ahamkara")){
   PetModels.Model m=PetModels.get(skin);
   if(m==null)return;
   int a=g.action(),lit=g.getEntityData().get(RaidMobs.Ghoul.EYES);
   java.util.Map<String,Float> big=new java.util.HashMap<>();
   for(int i=0;i<EYE.length;i++)if((lit>>i&1)!=0)big.put(EYE[i],1.15f);
   pose.pushPose();
   pose.mulPose(Axis.YP.rotationDegrees(180-net.minecraft.util.Mth.rotLerp(partial,g.yRotO,g.getYRot())));
   float s=g.getScale()*3f/16f;pose.scale(s,s,s);   // 3 x the modelled size in the rooms, the plugin scales it up on the top floor
   int l=LightTexture.pack(Math.max(11,LightTexture.block(light)),LightTexture.sky(light));
   m.draw(g,(g.tickCount+partial)/20f,a>=10&&a<10+AHAM.length?AHAM[a-10]:"idle",big,pose,buffers.getBuffer(RenderType.entityCutoutNoCull(m.texture)),OverlayTexture.pack(0,g.hurtTime>0),l);
   pose.popPose();
   super.render(g,yaw,partial,pose,buffers,light);
   return;
  }
  if(skin.equals("void_dragon")){
   PetModels.Model m=PetModels.get(skin);
   if(m==null)return;
   int a=g.action();
   pose.pushPose();
   pose.mulPose(Axis.YP.rotationDegrees(180-net.minecraft.util.Mth.rotLerp(partial,g.yRotO,g.getYRot())));
   pose.mulPose(Axis.XP.rotationDegrees(-net.minecraft.util.Mth.lerp(partial,g.xRotO,g.getXRot())));
   float s=g.getScale()/8f;pose.scale(s,s,s);   // modelled at half size
   int lit=LightTexture.pack(Math.max(11,LightTexture.block(light)),LightTexture.sky(light));   // never a black shape against the night sky
   m.draw(g,(g.tickCount+partial)/20f,a>=10&&a<10+DRAGON.length?DRAGON[a-10]:a==1?"walk":"idle",pose,buffers.getBuffer(RenderType.entityCutoutNoCull(m.texture)),OverlayTexture.pack(0,g.hurtTime>0),lit);
   pose.popPose();
   super.render(g,yaw,partial,pose,buffers,light);
   return;
  }
  if(!g.isInvisible()){
   PetModels.Model m=PetModels.get(skin);
   if(m!=null){
    int action=g.action();
    if(action==0&&g.walkAnimation.speed(partial)>.02f)action=1;
    pose.pushPose();
    float body=net.minecraft.util.Mth.rotLerp(partial,g.yBodyRotO,g.yBodyRot);
    pose.mulPose(Axis.YP.rotationDegrees(180-body));
    if(g.deathTime>0){float f=Math.min(1,(g.deathTime+partial-1)/12f);pose.mulPose(Axis.ZP.rotationDegrees(f*90));}
    float s=g.getScale()/16f;pose.scale(s,s,s);
    boolean hurt=g.hurtTime>0||g.deathTime>0;
    if(skin.startsWith("husk_"))m.draw(g,(g.tickCount+partial)/20f,HUSK[Math.min(action,4)],pose,buffers.getBuffer(RenderType.entityCutoutNoCull(m.texture)),OverlayTexture.pack(0,hurt),LightTexture.pack(Math.max(7,LightTexture.block(light)),LightTexture.sky(light)));
    else m.draw(g,(g.tickCount+partial)/20f,action,false,pose,buffers.getBuffer(RenderType.entityCutoutNoCull(m.texture)),OverlayTexture.pack(0,hurt),light);
    pose.popPose();
   }
  }
  super.render(g,yaw,partial,pose,buffers,light);
 }
}
