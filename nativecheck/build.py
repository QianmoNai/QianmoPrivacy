from pathlib import Path
import subprocess,os,secrets,zipfile
os.chdir(Path(__file__).resolve().parent)
jdk_env=os.environ.get('JAVA_HOME_LOCAL') or os.environ.get('JAVA_HOME')
bt_env=os.environ.get('ANDROID_BT')
jar_env=os.environ.get('ANDROID_JAR')
if not (jdk_env and bt_env and jar_env):
 raise SystemExit('Set JAVA_HOME_LOCAL (or JAVA_HOME), ANDROID_BT, and ANDROID_JAR; see README')
jdk=Path(jdk_env)/'bin'
bt=Path(bt_env).resolve()
sdk=Path(jar_env).resolve()
def run(*a): subprocess.run([str(x) for x in a],check=True)
def java(*a):run(jdk/'java.exe',*a)
d=Path('out');d.mkdir(exist_ok=True)
if not Path('key.jks').exists():
 Path('pw').write_text(secrets.token_hex(22))
 run(jdk/'keytool.exe','-genkeypair','-keystore','key.jks','-storepass:file','pw','-keypass:file','pw','-alias','local','-keyalg','RSA','-keysize',3072,'-validity',5000,'-dname','CN=Local Native Check')
classes=d/'classes';classes.mkdir(exist_ok=True)
run(bt/'aapt2.exe','compile','--dir','src/res','-o',d/'res.zip')
run(bt/'aapt2.exe','link','-I',sdk,'--manifest','src/AndroidManifest.xml','-o',d/'base.apk',d/'res.zip')
run(jdk/'javac.exe','-encoding','UTF-8','--release','8','-classpath',sdk,'-d',classes,*Path('src').glob('*.java'))
run(jdk/'jar.exe','cf',d/'app.jar','-C',classes,'.')
java('-cp',bt/'lib/d8.jar','com.android.tools.r8.D8','--min-api','28','--lib',sdk,'--output',d,d/'app.jar')
with zipfile.ZipFile(d/'base.apk','a') as z:z.write(d/'classes.dex','classes.dex')
run(bt/'zipalign.exe','-f','4',d/'base.apk',d/'aligned.apk')
java('-jar',bt/'lib/apksigner.jar','sign','--ks','key.jks','--ks-pass','file:pw','--out','NativeCheck.apk',d/'aligned.apk')
java('-jar',bt/'lib/apksigner.jar','verify','--print-certs','NativeCheck.apk')
