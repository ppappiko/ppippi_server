package dev.pipi.facilities;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.warden.Warden;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

/**
 * 심연의 감시자 워든 (딥 다크 시티 레이드 보스): the fight still runs on a vanilla warden, only its looks are replaced
 * by pets/raid_warden.bbmodel (dev/art/make-warden-boss.mjs). PipiLife RaidDeepDark names the motion through the
 * safe-fall-distance attribute, which every client gets by itself and which does nothing for a boss without gravity:
 * 100 + motion * 2, plus 1 on every other start so that the same motion can play twice in a row. Any other warden stays vanilla.
 */
final class RaidWardenRenderer extends WardenRenderer {
 /** same order as RaidDeepDark.Fight POSE_* */
 private static final String[] MOVES={"idle","walk","run","sonic","slam","stomp","windup","charge","crash","groggy","dig","emerge","gather","release","death"};
 /** the model is drawn bigger than a vanilla warden; this keeps it about as big, so that hits look fair */
 private static final float SIZE=.76f;
 private final java.util.WeakHashMap<Warden,Integer> last=new java.util.WeakHashMap<>();
 RaidWardenRenderer(EntityRendererProvider.Context c){super(c);}

 /** -1 = an ordinary warden. */
 private static int code(Warden w){
  var a=w.getAttribute(Attributes.SAFE_FALL_DISTANCE);
  if(a==null)return -1;
  int v=(int)Math.round(a.getBaseValue())-100;
  return v<0||v>=MOVES.length*2?-1:v;
 }
 /** arms and ears reach far out of the hitbox: do not cull them at the edge of the screen */
 @Override public boolean shouldRender(Warden w,Frustum f,double x,double y,double z){
  return super.shouldRender(w,f,x,y,z)||code(w)>=0&&w.shouldRender(x,y,z)&&f.isVisible(w.getBoundingBox().inflate(w.getScale()*2));
 }
 @Override public void render(Warden w,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
  int code=code(w);
  PetModels.Model m=code<0?null:PetModels.get("raid_warden");
  if(m==null){super.render(w,yaw,partial,pose,buffers,light);return;}
  Integer before=last.put(w,code);
  if(before!=null&&before!=code)m.restart(w);
  if(w.isInvisible())return;
  pose.pushPose();
  pose.mulPose(Axis.YP.rotationDegrees(180-net.minecraft.util.Mth.rotLerp(partial,w.yRotO,w.getYRot())));
  float s=w.getScale()*SIZE/16f;pose.scale(s,s,s);
  int lit=LightTexture.pack(Math.max(9,LightTexture.block(light)),LightTexture.sky(light));   // readable in the dark arena
  m.draw(w,(w.tickCount+partial)/20f,MOVES[code/2],pose,buffers.getBuffer(RenderType.entityCutoutNoCull(m.texture)),OverlayTexture.pack(0,w.hurtTime>0),lit);
  pose.popPose();
  if(shouldShowName(w))renderNameTag(w,w.getDisplayName(),pose,buffers,light,partial);
 }
}
