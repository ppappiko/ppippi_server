package dev.pipi.facilities;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.registries.*;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.bus.api.IEventBus;
public final class PipiPets {
 static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,"pipifacilities");
 static final DeferredHolder<EntityType<?>,EntityType<Pet>> SPARROW=register("pet_sparrow",.5f,.65f);
 static final DeferredHolder<EntityType<?>,EntityType<Pet>> FROG=register("pet_frog",.65f,.55f);
 static final DeferredHolder<EntityType<?>,EntityType<Pet>> CAT=register("pet_cat",.55f,.75f);
 static final DeferredHolder<EntityType<?>,EntityType<Pet>> RABBIT=register("pet_rabbit",.55f,1.05f);
 static final DeferredHolder<EntityType<?>,EntityType<Pet>> FOX=register("pet_fox",.6f,.8f);
 static final DeferredHolder<EntityType<?>,EntityType<Pet>> REDPANDA=register("pet_redpanda",.6f,.75f);
 static final DeferredHolder<EntityType<?>,EntityType<Pet>> OTTER=register("pet_otter",.65f,.85f);
 static final DeferredHolder<EntityType<?>,EntityType<Pet>> TORTOISE=register("pet_tortoise",.85f,.65f);
 static final DeferredHolder<EntityType<?>,EntityType<Pet>> RACCOON=register("pet_raccoon",.7f,.85f);
 static final DeferredHolder<EntityType<?>,EntityType<Pet>> MOLE=register("pet_mole",.75f,.65f);
 static final DeferredHolder<EntityType<?>,EntityType<Pet>> THUNDERSHEEP=register("pet_thundersheep",.8f,.85f);
 static final DeferredHolder<EntityType<?>,EntityType<Pet>> MOONBEAR=register("pet_moonbear",.7f,.85f);
 static final DeferredHolder<EntityType<?>,EntityType<Pet>> FERRET=register("pet_ferret",.65f,.7f);
 static final DeferredHolder<EntityType<?>,EntityType<Pet>> ANGELPIG=register("pet_angelpig",.75f,.95f);
 static final DeferredHolder<EntityType<?>,EntityType<Pet>> SUNLIZARD=register("pet_sunlizard",.7f,.5f);
 static final DeferredHolder<EntityType<?>,EntityType<Pet>> VAMPBAT=register("pet_vampbat",.6f,.7f);
 static final DeferredHolder<EntityType<?>,EntityType<Pet>> COW=register("pet_cow",.64f,.76f);
 // 신규 13종 (모델·컨셉만, 2026-11-20)
 static final DeferredHolder<EntityType<?>,EntityType<Pet>> BEAVER=register("pet_beaver",0.32f,0.44f);
 static final DeferredHolder<EntityType<?>,EntityType<Pet>> HERMITCRAB=register("pet_hermitcrab",0.36f,0.56f);
 static final DeferredHolder<EntityType<?>,EntityType<Pet>> PENGUIN=register("pet_penguin",0.32f,0.72f);
 static final DeferredHolder<EntityType<?>,EntityType<Pet>> DEER=register("pet_deer",0.24f,1.04f);
 static final DeferredHolder<EntityType<?>,EntityType<Pet>> OSTRICH=register("pet_ostrich",0.36f,1.16f);
 static final DeferredHolder<EntityType<?>,EntityType<Pet>> RHINO=register("pet_rhino",0.48f,0.68f);
 static final DeferredHolder<EntityType<?>,EntityType<Pet>> MONKEY=register("pet_monkey",0.28f,0.76f);
 static final DeferredHolder<EntityType<?>,EntityType<Pet>> OWL=register("pet_owl",0.36f,0.80f);
 static final DeferredHolder<EntityType<?>,EntityType<Pet>> SQUIRREL=register("pet_squirrel",0.20f,0.68f);
 static final DeferredHolder<EntityType<?>,EntityType<Pet>> HEDGEHOG=register("pet_hedgehog",0.32f,0.34f);
 static final DeferredHolder<EntityType<?>,EntityType<Pet>> CLOUDSHEEP=register("pet_cloudsheep",0.40f,0.60f);
 static final DeferredHolder<EntityType<?>,EntityType<Pet>> CLOCKFOX=register("pet_clockfox",0.24f,0.54f);
 static final DeferredHolder<EntityType<?>,EntityType<Pet>> BEETLE=register("pet_beetle",0.36f,0.48f);
 // 적성 기획 추가 4종 (2026-11-27)
 static final DeferredHolder<EntityType<?>,EntityType<Pet>> BEE=register("pet_bee",0.36f,0.60f);
 static final DeferredHolder<EntityType<?>,EntityType<Pet>> WOODPECKER=register("pet_woodpecker",0.28f,0.80f);
 static final DeferredHolder<EntityType<?>,EntityType<Pet>> HAMSTER=register("pet_hamster",0.36f,0.64f);
 static final DeferredHolder<EntityType<?>,EntityType<Pet>> FAIRY=register("pet_fairy",0.32f,0.84f);
 /** Per-species model scale (also scales the hitbox height; hitbox width is capped below 1 block so worker pets fit 1-wide paths). Mirrors dev/art/pet-sizes.mjs. */
 private static final class Sizes{static final java.util.Map<String,Float> SIZE=java.util.Map.ofEntries(java.util.Map.entry("sparrow",0.43f),java.util.Map.entry("bee",0.55f),java.util.Map.entry("woodpecker",0.55f),java.util.Map.entry("hamster",0.5f),java.util.Map.entry("fairy",0.6f),java.util.Map.entry("rabbit",0.52f),java.util.Map.entry("ferret",0.53f),java.util.Map.entry("mole",0.45f),java.util.Map.entry("squirrel",0.51f),java.util.Map.entry("hedgehog",0.61f),java.util.Map.entry("hermitcrab",0.62f),java.util.Map.entry("owl",0.63f),java.util.Map.entry("frog",0.71f),java.util.Map.entry("vampbat",0.68f),java.util.Map.entry("cat",0.71f),java.util.Map.entry("fox",0.72f),java.util.Map.entry("otter",0.89f),java.util.Map.entry("redpanda",0.82f),java.util.Map.entry("beaver",0.55f),java.util.Map.entry("penguin",0.74f),java.util.Map.entry("monkey",0.84f),java.util.Map.entry("raccoon",0.78f),java.util.Map.entry("angelpig",1.06f),java.util.Map.entry("clockfox",0.78f),java.util.Map.entry("beetle",0.83f),java.util.Map.entry("deer",1.02f),java.util.Map.entry("sunlizard",1.27f),java.util.Map.entry("ostrich",1.26f),java.util.Map.entry("cow",1.38f),java.util.Map.entry("thundersheep",1.39f),java.util.Map.entry("cloudsheep",1.17f),java.util.Map.entry("tortoise",1.03f),java.util.Map.entry("rhino",1.6f),java.util.Map.entry("moonbear",1.54f));}
 public static float size(String skin){return Sizes.SIZE.getOrDefault(skin,1f);}
 static DeferredHolder<EntityType<?>,EntityType<Pet>> register(String id,float width,float height){String skin=id.substring(4);float k=size(skin);return TYPES.register(id,()->EntityType.Builder.of(Pet::new,MobCategory.CREATURE).sized(Math.min(width*1.56f*k,.95f),height*1.56f*k).clientTrackingRange(10).build("pipifacilities:"+id));}
 static void init(IEventBus bus){RaidMobs.init(bus);TYPES.register(bus);PetAudio.init(bus);bus.addListener(PipiPets::attributes);}
 static void attributes(EntityAttributeCreationEvent e){for(var t:new EntityType[]{SPARROW.get(),FROG.get(),CAT.get(),RABBIT.get(),FOX.get(),REDPANDA.get(),OTTER.get(),TORTOISE.get(),RACCOON.get(),MOLE.get(),THUNDERSHEEP.get(),MOONBEAR.get(),FERRET.get(),ANGELPIG.get(),SUNLIZARD.get(),VAMPBAT.get(),COW.get(),BEAVER.get(),HERMITCRAB.get(),PENGUIN.get(),DEER.get(),OSTRICH.get(),RHINO.get(),MONKEY.get(),OWL.get(),SQUIRREL.get(),HEDGEHOG.get(),CLOUDSHEEP.get(),CLOCKFOX.get(),BEETLE.get(),BEE.get(),WOODPECKER.get(),HAMSTER.get(),FAIRY.get()})e.put(t,Mob.createMobAttributes().add(Attributes.MAX_HEALTH,24).add(Attributes.MOVEMENT_SPEED,.18).add(Attributes.FOLLOW_RANGE,16).build());}
 public static Object spawn(Object level,String species,double x,double y,double z){ServerLevel world=(ServerLevel)level;EntityType<Pet> type=switch(species){case "sparrow"->SPARROW.get();case "frog"->FROG.get();case "cat"->CAT.get();case "rabbit"->RABBIT.get();case "fox"->FOX.get();case "redpanda"->REDPANDA.get();case "otter"->OTTER.get();case "tortoise"->TORTOISE.get();case "raccoon"->RACCOON.get();case "mole"->MOLE.get();case "thundersheep"->THUNDERSHEEP.get();case "moonbear"->MOONBEAR.get();case "ferret"->FERRET.get();case "angelpig"->ANGELPIG.get();case "sunlizard"->SUNLIZARD.get();case "vampbat"->VAMPBAT.get();case "cow"->COW.get();case "beaver"->BEAVER.get();case "hermitcrab"->HERMITCRAB.get();case "penguin"->PENGUIN.get();case "deer"->DEER.get();case "ostrich"->OSTRICH.get();case "rhino"->RHINO.get();case "monkey"->MONKEY.get();case "owl"->OWL.get();case "squirrel"->SQUIRREL.get();case "hedgehog"->HEDGEHOG.get();case "cloudsheep"->CLOUDSHEEP.get();case "clockfox"->CLOCKFOX.get();case "beetle"->BEETLE.get();case "bee"->BEE.get();case "woodpecker"->WOODPECKER.get();case "hamster"->HAMSTER.get();case "fairy"->FAIRY.get();default->throw new IllegalArgumentException(species);};Pet pet=type.create(world);pet.moveTo(x,y,z,0,0);world.addFreshEntity(pet);return pet;}
 public static void worker(Object entity,int state,double x,double y,double z,int task,String group){if(entity instanceof Pet pet){pet.getEntityData().set(Pet.TASK,task);pet.getEntityData().set(Pet.GROUP,group);pet.worker=true;pet.setNoGravity(true);pet.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);pet.desired=state;pet.tx=x;pet.ty=y;pet.tz=z;}}
 /** 빛나는 개체: drawn this much bigger (render only; the hitbox stays so worker pets still fit narrow paths). */
 public static final float SHINY_SCALE=2.7f;   // 빛나는 펫: 1.8 -> 2.7 (2026-11-27, 0.5배 더)
 /** Plugin bridge: 빛나는 개체 (same look, much bigger, constant sparkles on the client; saved with the entity). */
 public static void shiny(Object entity,boolean on){if(entity instanceof Pet pet)pet.getEntityData().set(Pet.SHINY,on);}
 /** Plugin bridge: 치장 탈것 스킨, see Pet#look. */
 public static void look(Object entity,String look){if(entity instanceof Pet pet)pet.getEntityData().set(Pet.LOOK,look==null?"":look);}
 public static boolean isShiny(Object entity){return entity instanceof Pet pet&&pet.isShiny();}
 public static void face(Object entity,double x,double z){if(entity instanceof Pet pet){pet.focusX=x;pet.focusZ=z;}}
 public static boolean reached(Object entity,double x,double y,double z){return entity instanceof Pet pet&&pet.reached(x,y,z);}
 /**
  * Plugin bridge (PipiLife, by reflection): turns this pet into a player mount. Ground only.
  * speed = ridden movement speed (horse is ~0.225), seat = extra rider height in blocks, step = blocks it climbs without jumping.
  */
 public static void mount(Object entity,float speed,float seat,float jump){if(entity instanceof Pet pet){pet.worker=false;pet.goalSelector.removeAllGoals(g->true);pet.targetSelector.removeAllGoals(g->true);pet.getNavigation().stop();pet.setNoGravity(false);pet.getEntityData().set(Pet.MOUNT,true);pet.getEntityData().set(Pet.MOUNT_SPEED,speed);pet.getEntityData().set(Pet.MOUNT_SEAT,seat);pet.getEntityData().set(Pet.MOUNT_JUMP,jump);}}
 public static final class Pet extends PathfinderMob implements PlayerRideableJumping {
  private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> ACTION=net.minecraft.network.syncher.SynchedEntityData.defineId(Pet.class,net.minecraft.network.syncher.EntityDataSerializers.INT);
  private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> TASK=net.minecraft.network.syncher.SynchedEntityData.defineId(Pet.class,net.minecraft.network.syncher.EntityDataSerializers.INT);
  private static final net.minecraft.network.syncher.EntityDataAccessor<String> GROUP=net.minecraft.network.syncher.SynchedEntityData.defineId(Pet.class,net.minecraft.network.syncher.EntityDataSerializers.STRING);
  private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> MOUNT=net.minecraft.network.syncher.SynchedEntityData.defineId(Pet.class,net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);
  private static final net.minecraft.network.syncher.EntityDataAccessor<Float> MOUNT_SPEED=net.minecraft.network.syncher.SynchedEntityData.defineId(Pet.class,net.minecraft.network.syncher.EntityDataSerializers.FLOAT);
  private static final net.minecraft.network.syncher.EntityDataAccessor<Float> MOUNT_SEAT=net.minecraft.network.syncher.SynchedEntityData.defineId(Pet.class,net.minecraft.network.syncher.EntityDataSerializers.FLOAT);
  private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> SHINY=net.minecraft.network.syncher.SynchedEntityData.defineId(Pet.class,net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);
  public boolean isShiny(){return entityData.get(SHINY);}
  /** 치장: model drawn instead of the pet's own ("skin_<pet>"), empty = its own. */
  private static final net.minecraft.network.syncher.EntityDataAccessor<String> LOOK=net.minecraft.network.syncher.SynchedEntityData.defineId(Pet.class,net.minecraft.network.syncher.EntityDataSerializers.STRING);
  public String look(){return entityData.get(LOOK);}
  /** Constant glitter around a 빛나는 개체: twinkles all around its (enlarged) body, a sparkle burst every 2 s. */
  private void shinySparkles(){
   double w=getBbWidth()*SHINY_SCALE*.9+.4,h=getBbHeight()*SHINY_SCALE;
   for(int i=0;i<2;i++){double a=random.nextDouble()*Math.PI*2,r=w*(.5+random.nextDouble()*.6);
    var type=switch(random.nextInt(3)){case 0->net.minecraft.core.particles.ParticleTypes.END_ROD;case 1->net.minecraft.core.particles.ParticleTypes.WAX_ON;default->net.minecraft.core.particles.ParticleTypes.GLOW;};
    level().addParticle(type,getX()+Math.cos(a)*r,getY()+random.nextDouble()*h,getZ()+Math.sin(a)*r,0,.015,0);}
   if(tickCount%40==0)for(int i=0;i<10;i++){double a=i*Math.PI/5;level().addParticle(net.minecraft.core.particles.ParticleTypes.FIREWORK,getX(),getY()+h*.6,getZ(),Math.cos(a)*.12,.05,Math.sin(a)*.12);}
  }
  @Override public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag){super.addAdditionalSaveData(tag);if(isShiny())tag.putBoolean("PipiShiny",true);}
  @Override public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag){super.readAdditionalSaveData(tag);entityData.set(SHINY,tag.getBoolean("PipiShiny"));}
  private static final net.minecraft.network.syncher.EntityDataAccessor<Float> MOUNT_JUMP=net.minecraft.network.syncher.SynchedEntityData.defineId(Pet.class,net.minecraft.network.syncher.EntityDataSerializers.FLOAT);
  public int task(){return entityData.get(TASK);}
  public String soundGroup(){return entityData.get(GROUP);}
  private boolean worker;private int desired;private double tx,ty,tz;private double focusX=Double.NaN,focusZ;
  @Override protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder){super.defineSynchedData(builder);builder.define(ACTION,0);builder.define(TASK,0);builder.define(GROUP,"");builder.define(MOUNT,false);builder.define(MOUNT_SPEED,.3f);builder.define(MOUNT_SEAT,0f);builder.define(MOUNT_JUMP,.5f);builder.define(SHINY,false);builder.define(LOOK,"");}
  public int action(){return entityData.get(ACTION);}
  /** Render-only lift in blocks (PetRenderers): the sparrow / baby rock dragon fly low while they move or work, the dragon and the fairy lift higher while ridden. */
  public float hover,hoverO;
  private void clientFx(){
   hoverO=hover;boolean moving=action()==1||walkAnimation.speed()>.015f;float target=0;
   if(getType()==SPARROW.get()&&(moving||action()==2))target=.3f;
   if(getType()==FAIRY.get()&&isVehicle())target=2.4f;   // 포포: 플레이어 머리 위로 떠서 두 팔을 붙잡는다
   if(getType()==TORTOISE.get())target=isVehicle()?1f:moving||action()==2?.3f:0;   // 아기 바위 용: 활동할 때 참새만큼, 태우면 한 칸 위를 난다
   hover+=(target-hover)*.12f;if(Math.abs(target-hover)<.002f)hover=target;
   if(getType()==TORTOISE.get()&&action()==2&&!isVehicle()&&!isInvisible()){   // 바위 뱉기: work anim 1.6 s = 32 ticks, rock leaves the mouth at tick 13, lands at ~29
    int ph=tickCount%32;double k=size("tortoise")*getScale()*(isShiny()?SHINY_SCALE:1f)*1.014/16,yaw=Math.toRadians(yBodyRot),fx=-Math.sin(yaw),fz=Math.cos(yaw);
    var rock=new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK,net.minecraft.world.level.block.Blocks.COBBLESTONE.defaultBlockState());
    if(ph==13){double x=getX()+fx*17*k,y=getY()+17*k+hover,z=getZ()+fz*17*k;for(int i=0;i<6;i++)level().addParticle(rock,x,y,z,fx*.15+(random.nextDouble()-.5)*.1,.08,fz*.15+(random.nextDouble()-.5)*.1);
     level().playLocalSound(getX(),getY(),getZ(),net.minecraft.sounds.SoundEvents.STONE_BREAK,net.minecraft.sounds.SoundSource.NEUTRAL,.45f,1.5f,false);}
    if(ph==29){double x=getX()+fx*33*k,y=getY()+.05,z=getZ()+fz*33*k;for(int i=0;i<10;i++)level().addParticle(rock,x,y,z,(random.nextDouble()-.5)*.2,.15,(random.nextDouble()-.5)*.2);
     level().playLocalSound(x,y,z,net.minecraft.sounds.SoundEvents.STONE_PLACE,net.minecraft.sounds.SoundSource.NEUTRAL,.55f,.8f,false);}
   }
   if(getType()==SUNLIZARD.get()&&!isInvisible()&&tickCount%2==0){ // fire on the tail tip (model 0,4,16 behind the body)
    double k=size("sunlizard")*getScale()*(isShiny()?SHINY_SCALE:1f)*1.014/16,yaw=Math.toRadians(yBodyRot),bx=Math.sin(yaw),bz=-Math.cos(yaw);
    double x=getX()+bx*17.2*k,y=getY()+4.4*k+hover,z=getZ()+bz*17.2*k;
    level().addParticle(net.minecraft.core.particles.ParticleTypes.FLAME,x+(random.nextDouble()-.5)*.08,y,z+(random.nextDouble()-.5)*.08,0,.012,0);
    if(random.nextInt(3)==0)level().addParticle(net.minecraft.core.particles.ParticleTypes.SMALL_FLAME,x,y+.08,z,(random.nextDouble()-.5)*.01,.02,(random.nextDouble()-.5)*.01);
    if(random.nextInt(8)==0)level().addParticle(net.minecraft.core.particles.ParticleTypes.SMOKE,x,y+.15,z,0,.02,0);
   }
  }
  private java.util.List<PetRoutes.Cell> route=java.util.List.of();private int waypoint,repath,stuck;private double planX=Double.NaN,planY,planZ,lastX,lastZ;private boolean arrived;
  public boolean reached(double x,double y,double z){return arrived&&Math.abs(tx-x)<.05&&Math.abs(ty-y)<.05&&Math.abs(tz-z)<.05;}
  private boolean clear(PetRoutes.Cell p){
   var pos=new net.minecraft.core.BlockPos(p.x(),p.y(),p.z());if(!level().hasChunkAt(pos)||!level().getFluidState(pos).isEmpty())return false;
   var below=pos.below();if(level().getBlockState(below).getCollisionShape(level(),below).isEmpty())return false;
   var block=level().getBlockState(below).getBlock();if(block==net.minecraft.world.level.block.Blocks.MAGMA_BLOCK||block==net.minecraft.world.level.block.Blocks.CAMPFIRE||block==net.minecraft.world.level.block.Blocks.CACTUS)return false;
   double half=getBbWidth()/2+.04;var box=new net.minecraft.world.phys.AABB(p.x()+.5-half,p.y()+.02,p.z()+.5-half,p.x()+.5+half,p.y()+getBbHeight()-.02,p.z()+.5+half);
   return !level().getBlockCollisions(this,box).iterator().hasNext();
  }
  @Override public void tick(){super.tick();
   if(level().isClientSide&&isShiny()&&!isInvisible())shinySparkles();
   if(level().isClientSide)clientFx();
   if(level().isClientSide||!worker)return;
   boolean changed=Double.isNaN(planX)||Math.abs(tx-planX)>.05||Math.abs(ty-planY)>.05||Math.abs(tz-planZ)>.05;
   if(changed||(!arrived&&--repath<=0)){
    planX=tx;planY=ty;planZ=tz;arrived=false;waypoint=0;stuck=0;repath=60;
    java.util.Map<PetRoutes.Cell,Boolean> occupancy=new java.util.HashMap<>();
    route=PetRoutes.find(new PetRoutes.Cell(net.minecraft.util.Mth.floor(getX()),net.minecraft.util.Mth.floor(getY()+.1),net.minecraft.util.Mth.floor(getZ())),new PetRoutes.Cell(net.minecraft.util.Mth.floor(tx),net.minecraft.util.Mth.floor(ty+.1),net.minecraft.util.Mth.floor(tz)),cell->occupancy.computeIfAbsent(cell,this::clear));
   }
   if(waypoint<route.size()){
    var point=route.get(waypoint);double dx=point.x()+.5-getX(),dy=point.y()-getY(),dz=point.z()+.5-getZ(),dist=Math.hypot(dx,dz);
    if(dist<.13&&Math.abs(dy)<.3){waypoint++;if(waypoint==route.size())arrived=true;}
    else {double step=Math.min(.07,dist);move(MoverType.SELF,new net.minecraft.world.phys.Vec3(dist>.001?dx/dist*step:0,Math.clamp(dy,-.12,.12),dist>.001?dz/dist*step:0));float angle=(float)(Math.toDegrees(Math.atan2(dz,dx))-90);setYRot(net.minecraft.util.Mth.approachDegrees(getYRot(),angle,10));yBodyRot=getYRot();if(Math.hypot(getX()-lastX,getZ()-lastZ)<.003)stuck++;else stuck=0;if(stuck>20){route=java.util.List.of();waypoint=0;repath=10;stuck=0;}}
   }
   if(arrived&&!Double.isNaN(focusX)){double dx=focusX-getX(),dz=focusZ-getZ();if(dx*dx+dz*dz>.0025){float angle=(float)(Math.toDegrees(Math.atan2(dz,dx))-90);setYRot(net.minecraft.util.Mth.approachDegrees(getYRot(),angle,10));yBodyRot=getYRot();setYHeadRot(getYRot());}}
   lastX=getX();lastZ=getZ();entityData.set(ACTION,arrived?desired:waypoint<route.size()?1:0);
  }


  public Pet(EntityType<? extends PathfinderMob> type,Level level){super(type,level);}

  // ---- 탈것 (지상): 플레이어가 조종하고 클라이언트가 움직임을 계산한다 (말과 같은 방식)
  public boolean isMount(){return entityData.get(MOUNT);}
  private float pendingJump;
  @Override public LivingEntity getControllingPassenger(){return isMount()&&getFirstPassenger() instanceof Player rider?rider:super.getControllingPassenger();}
  @Override protected void tickRidden(Player rider,net.minecraft.world.phys.Vec3 input){
   super.tickRidden(rider,input);
   setRot(rider.getYRot(),rider.getXRot()*.5f);yRotO=yBodyRot=yHeadRot=getYRot();
   if(pendingJump>0&&onGround()){var v=getDeltaMovement();setDeltaMovement(v.x,entityData.get(MOUNT_JUMP)*pendingJump,v.z);hasImpulse=true;pendingJump=0;}
  }
  @Override protected net.minecraft.world.phys.Vec3 getRiddenInput(Player rider,net.minecraft.world.phys.Vec3 input){float strafe=rider.xxa*.5f,forward=rider.zza;if(forward<=0)forward*=.25f;return new net.minecraft.world.phys.Vec3(strafe,0,forward);}
  @Override protected float getRiddenSpeed(Player rider){return entityData.get(MOUNT_SPEED);}
  @Override public float maxUpStep(){return isMount()?1.05f:super.maxUpStep();}
  /** Top of the model body bone (pixels, 16 = 1 block at size 1) per skin, from the .bbmodel: the rider sits on the back, not on the hitbox top. */
  static final java.util.Map<String,Float> BACK=java.util.Map.ofEntries(java.util.Map.entry("angelpig",7.5f),java.util.Map.entry("beaver",9f),java.util.Map.entry("bee",9.8f),java.util.Map.entry("beetle",9f),java.util.Map.entry("cat",9.6f),java.util.Map.entry("clockfox",9.5f),java.util.Map.entry("cloudsheep",17.8f),java.util.Map.entry("cow",13f),java.util.Map.entry("deer",14f),java.util.Map.entry("fairy",11.5f),java.util.Map.entry("fox",9f),java.util.Map.entry("frog",7f),java.util.Map.entry("hamster",10.2f),java.util.Map.entry("hedgehog",10.4f),java.util.Map.entry("hermitcrab",5f),java.util.Map.entry("mole",7f),java.util.Map.entry("monkey",11f),java.util.Map.entry("moonbear",12.5f),java.util.Map.entry("ostrich",18.4f),java.util.Map.entry("otter",8f),java.util.Map.entry("owl",9.5f),java.util.Map.entry("penguin",7.5f),java.util.Map.entry("rabbit",10.5f),java.util.Map.entry("raccoon",10f),java.util.Map.entry("redpanda",8.8f),java.util.Map.entry("rhino",17.5f),java.util.Map.entry("sparrow",8f),java.util.Map.entry("squirrel",7.5f),java.util.Map.entry("sunlizard",7.4f),java.util.Map.entry("thundersheep",13f),java.util.Map.entry("tortoise",11.5f),java.util.Map.entry("vampbat",12f),java.util.Map.entry("woodpecker",10.4f));
  /** Seat heights of the mount skins (dev/art/make-mount-skins.mjs: top of the saddle / ball / back). */
  static final java.util.Map<String,Float> SKIN_BACK=java.util.Map.of("skin_redpanda",10.7f,"skin_thundersheep",13f,"skin_ostrich",18.7f,"skin_penguin",8.2f,"skin_rhino",17f,"skin_tortoise",11.7f,"skin_deer",14.9f);
  @Override protected net.minecraft.world.phys.Vec3 getPassengerAttachmentPoint(Entity passenger,EntityDimensions dimensions,float scale){
   String id=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(getType()).getPath(),skin=id.startsWith("pet_")?id.substring(4):id;
   if(getType()==FAIRY.get())return new net.minecraft.world.phys.Vec3(0,.45f+.6f+entityData.get(MOUNT_SEAT),0);   // +.6 = 플레이어 앉은 자세 보정 (서 있는 탑승)   // 요정에게 매달려 발이 살짝 뜬다
   Float back=look().isEmpty()?BACK.get(skin):SKIN_BACK.getOrDefault(look(),BACK.get(skin));
   if(back==null)return super.getPassengerAttachmentPoint(passenger,dimensions,scale).add(0,entityData.get(MOUNT_SEAT),0);
   float px=size(skin)*getScale()*(isShiny()?SHINY_SCALE:1f)*1.014f/16f;   // same scale as PetRenderers
   float lift=getType()==TORTOISE.get()?(level().isClientSide?hover:1f):0;
   if(!shouldRiderSit())lift+=.6f;   // 서서 타면 발이 등에 닿게 (플레이어 탑승 기준점은 엉덩이 높이 .6)   // 바위 용은 날면서 태운다
   return new net.minecraft.world.phys.Vec3(0,back*px-.04f+entityData.get(MOUNT_SEAT)+lift,0);   // 등 위 (살짝 파묻히게)
  }
  /** 썬더쉽 공 위 · 펭이 보드 위에서는 서서, 포포에게는 매달려서 탄다 (PipiTravel RidePose poses the arms / legs). */
  @Override public boolean shouldRiderSit(){return getType()!=THUNDERSHEEP.get()&&getType()!=PENGUIN.get()&&getType()!=FAIRY.get();}
  @Override public boolean canJump(){return isMount()&&onGround();}
  @Override public void onPlayerJump(int power){if(!isMount())return;pendingJump=power>=90?1f:.4f+.6f*Math.max(0,power)/90f;}
  @Override public void handleStartJump(int power){}
  @Override public void handleStopJump(){}
  @Override public boolean causeFallDamage(float distance,float multiplier,net.minecraft.world.damagesource.DamageSource source){return !isMount()&&super.causeFallDamage(distance,multiplier,source);}
  @Override protected void registerGoals(){goalSelector.addGoal(0,new FloatGoal(this));goalSelector.addGoal(1,new PanicGoal(this,1.2));goalSelector.addGoal(3,new WaterAvoidingRandomStrollGoal(this,.8));goalSelector.addGoal(4,new LookAtPlayerGoal(this,Player.class,6));goalSelector.addGoal(5,new RandomLookAroundGoal(this));}
  @Override public boolean removeWhenFarAway(double distance){return false;}
 }
}
