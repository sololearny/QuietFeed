import java.util.*;
import com.android.tools.smali.dexlib2.*;
import com.android.tools.smali.dexlib2.iface.*;
import com.android.tools.smali.dexlib2.iface.instruction.*;
import com.android.tools.smali.dexlib2.iface.instruction.formats.*;
import com.android.tools.smali.dexlib2.iface.reference.*;
import com.android.tools.smali.dexlib2.immutable.*;
import com.android.tools.smali.dexlib2.immutable.reference.*;
import com.android.tools.smali.dexlib2.builder.*;
import com.android.tools.smali.dexlib2.builder.instruction.*;

class Preferences {
 static final String BOOL="Ljava/lang/Boolean;";
 static BuilderInstruction21c boolField(int reg,boolean val){
  return new BuilderInstruction21c(Opcode.SGET_OBJECT,reg,new ImmutableFieldReference(BOOL,val?"TRUE":"FALSE",BOOL));
 }
 static Method edit(Method m,Set<String> targets,boolean shared){
  MutableMethodImplementation method=new MutableMethodImplementation(m.getImplementation());
  var ins=method.getInstructions();
  for(int i=ins.size()-1;i>=0;i--){
   if(!(ins.get(i) instanceof ReferenceInstruction ref) || !(ref.getReference() instanceof StringReference s))continue;
   String key=s.getString();
   if(!targets.remove(key))continue;
   if(key.equals("morphe_shorts_player_type")){
    Instruction21c old=(Instruction21c)ins.get(i+1);
    FieldReference f=(FieldReference)old.getReference();
    if(!f.getName().equals("SHORTS_PLAYER"))throw new IllegalStateException(key);
    method.replaceInstruction(i+1,new BuilderInstruction21c(Opcode.SGET_OBJECT,old.getRegisterA(),new ImmutableFieldReference(f.getDefiningClass(),"REGULAR_PLAYER",f.getType())));
    System.out.println(key+" REGULAR_PLAYER");continue;
   }
   int j=i+1;
   while(j<i+6 && ins.get(j).getOpcode()!=Opcode.INVOKE_DIRECT)j++;
   Instruction35c init=(Instruction35c)ins.get(j);
   MethodReference ctor=(MethodReference)init.getReference();
   if(!ctor.getDefiningClass().endsWith("/BooleanSetting;") || !ctor.getName().equals("<init>") || !ctor.getParameterTypes().get(1).toString().equals(BOOL) || init.getRegisterD()!=((OneRegisterInstruction)ref).getRegisterA()) throw new IllegalStateException(key);
   int reg=init.getRegisterE();
   // Only override the default argument for this setting; restore the register right after.
   method.addInstruction(j+1,boolField(reg,shared));
   method.addInstruction(j,boolField(reg,!shared));
   System.out.println(key+" "+!shared);
  }
  return new ImmutableMethod(m.getDefiningClass(),m.getName(),m.getParameters(),m.getReturnType(),m.getAccessFlags(),m.getAnnotations(),m.getHiddenApiRestrictions(),method);
 }
 public static void main(String[] args)throws Exception{
  boolean shared=args[0].startsWith("shared");
  String targetClass=shared?"Lapp/morphe/extension/shared/settings/SharedYouTubeSettings;":"Lapp/morphe/extension/youtube/settings/Settings;";
  Set<String> keys=new HashSet<>();
  if(shared)keys.add("morphe_microg_remote_auth");
  else{
   for(String k:"channel history home live_streams notifications posts search subscriptions video_description button".split(" "))keys.add("morphe_hide_shorts_"+k);
   for(String k:"channel home subscriptions".split(" "))keys.add("morphe_hide_community_posts_"+k);
   keys.add("morphe_hide_posts_menu");
   keys.add("morphe_shorts_player_type");
   keys.add("morphe_disable_shorts_resuming_on_startup");
  }
  DexFile dex=DexFileFactory.loadDexFile(args[0],null);
  List<ClassDef> classes=new ArrayList<>();
  for(ClassDef c:dex.getClasses()){
   if(!targetClass.equals(c.getType())){classes.add(c);continue;}
   List<Method> methods=new ArrayList<>();
   for(Method m:c.getMethods())methods.add(m.getName().equals("<clinit>")?edit(m,keys,shared):m);
   classes.add(new ImmutableClassDef(c.getType(),c.getAccessFlags(),c.getSuperclass(),c.getInterfaces(),c.getSourceFile(),c.getAnnotations(),c.getFields(),methods));
  }
  if(!keys.isEmpty())throw new IllegalStateException(keys.toString());
  DexFileFactory.writeDexFile(args[1],new ImmutableDexFile(dex.getOpcodes(),classes));
 }
}
