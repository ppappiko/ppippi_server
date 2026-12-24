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
  e.registerEntityRenderer(RaidMobs.LORD.get(),c->new RaidMobRenderer(c,"boss_lord"));
  e.registerEntityRenderer(RaidMobs.VOID_DRAGON.get(),c->new RaidMobRenderer(c,"void_dragon"));
 }
 /** 공허의 드래곤 animations by action number (from 10 up, PipiLife VoidTower.pose()); 0 = idle, 1 = walk. */
 private static final String[] DRAGON={"fly","pass","tail","leap","wing","hop","breath","dive","land","roar","death"};
 /** 아함카라 animations by action number (from 10 up, PipiLife AhamkaraGate); 0 = idle. */
 private static final String[] AHAM={"appear","clawR","clawL","whipR","whipL","breath","stagger","eyehit","retreat","fall","wipe","death","riseR","riseL","swayR","swayL","liftR","liftL","lowerR","lowerL","blast","orb"};
 private static final String[] EYE={"eye_l1_glow","eye_l2_glow","eye_l3_glow","eye_l4_glow","eye_l5_glow","eye_r1_glow","eye_r2_glow","eye_r3_glow","eye_r4_glow","eye_r5_glow"};
 /** 통곡의 왕좌 mobs (dev/art/sorrow/moves.mjs) by action number: 0 idle, 1 walk, 2 attack, 3 second attack, 4 death, 5 hurt. */
 private static final java.util.Map<String,String[]> HIVE=java.util.Map.of(
  "hive_runner",new String[]{"idle","walk","attack","attack","death"},"hive_bomber",new String[]{"idle","walk","burst","burst","death"},
  "hive_acolyte",new String[]{"idle","walk","attack","attack","death"},"hive_knight",new String[]{"idle","walk","cannon","bash","death"},
  "hive_wizard",new String[]{"idle","walk","attack","attack","death"},"hive_keeper",new String[]{"idle","walk","leap","stun","death"},
  "hive_ogre",new String[]{"idle","walk","slam","beam","death"},"hive_tentacle",new String[]{"drain","drain","rise","drain","death","hurt"});
 /** 비탄의 군주: same order as PipiLife SorrowLord; action = 100 + motion * 2, plus 1 on every other start. */
 private static final String[] LORD={"idle","appear","throwR","throwL","axeR","axeL","expose","stun","groggy","rise","gather","wipe","vanish","death"};
 /** arm and fist turned so that the hand covers the face (scratch solver over the idle and the groggy pose) */
 private static final float[][] MASK={{85,22,-9},{-30,-4,5},{104,-19,6},{-21,2,-6}};
 private final java.util.WeakHashMap<RaidMobs.Ghoul,float[]> lift=new java.util.WeakHashMap<>();
 /** 심장런 husks by action number. */
 private static final String[] HUSK={"idle","walk","attack","shoot","rise"};
 @Override public ResourceLocation getTextureLocation(RaidMobs.Ghoul g){var m=PetModels.get(skin);return m!=null?m.texture:ResourceLocation.withDefaultNamespace("textures/misc/white.png");}
 @Override public void render(RaidMobs.Ghoul g,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
  if(skin.equals("boss_lord")){
   PetModels.Model m=PetModels.get(skin);
   if(m==null)return;
   int code=Math.max(0,g.action()-100),f=g.getEntityData().get(RaidMobs.Ghoul.EYES);
   float t=g.tickCount+partial;
   float[] st=lift.get(g);
   if(st==null)lift.put(g,st=new float[]{(f>>4&127)/127f,(f>>11&127)/127f,t,code});
   if((int)st[3]!=code){st[3]=code;m.restart(g);}
   float step=1-(float)Math.exp(-Math.max(0,Math.min(20,t-st[2]))*.35f);st[2]=t;   // the hands glide between the server's steps
   for(int s=0;s<2;s++)st[s]+=((f>>(s==0?4:11)&127)/127f-st[s])*step;
   java.util.Map<String,Float> big=new java.util.HashMap<>();
   java.util.Map<String,float[]> turn=new java.util.HashMap<>();
   for(int s=0;s<2;s++){
    String n=s==0?"r":"l";
    if((f>>s&1)!=0)big.put("open_"+n+"_glow",1.03f+.03f*(float)Math.sin(t*.4f));
    else if((f>>2+s&1)!=0)big.put("fire_"+n+"_glow",.8f+.15f*(float)Math.sin(t*.5f));
    if(st[s]>.004f){float[] a=MASK[s*2],b=MASK[s*2+1];float w=st[s]*st[s]*(3-2*st[s]);turn.put("arm_"+n,new float[]{a[0],a[1],a[2],w});turn.put("hand_"+n,new float[]{b[0],b[1],b[2],w});}
   }
   pose.pushPose();
   pose.mulPose(Axis.YP.rotationDegrees(180-net.minecraft.util.Mth.rotLerp(partial,g.yRotO,g.getYRot())));
   float s=g.getScale()/16f;pose.scale(s,s,s);
   m.draw(g,t/20f,LORD[Math.min(code/2,LORD.length-1)],big,turn,pose,buffers.getBuffer(RenderType.entityCutoutNoCull(m.texture)),OverlayTexture.NO_OVERLAY,LightTexture.pack(Math.max(10,LightTexture.block(light)),LightTexture.sky(light)));
   pose.popPose();
   return;
  }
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
    else if(HIVE.containsKey(skin)){String[] a=HIVE.get(skin);m.draw(g,(g.tickCount+partial)/20f,a[action<a.length?action:0],pose,buffers.getBuffer(RenderType.entityCutoutNoCull(m.texture)),OverlayTexture.pack(0,hurt),LightTexture.pack(Math.max(6,LightTexture.block(light)),LightTexture.sky(light)));}
    else m.draw(g,(g.tickCount+partial)/20f,action,false,pose,buffers.getBuffer(RenderType.entityCutoutNoCull(m.texture)),OverlayTexture.pack(0,hurt),light);
    pose.popPose();
   }
  }
  super.render(g,yaw,partial,pose,buffers,light);
 }
}
