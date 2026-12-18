import hashlib,os,subprocess,sys,secrets,zipfile,urllib.request,shutil
from pathlib import Path
os.chdir(Path(__file__).resolve().parent)
jdk_env=os.environ.get('JAVA_HOME_LOCAL') or os.environ.get('JAVA_HOME')
bt_env=os.environ.get('ANDROID_BT')
jar_env=os.environ.get('ANDROID_JAR')
if not (jdk_env and bt_env and jar_env):
 sys.exit('Set JAVA_HOME_LOCAL (or JAVA_HOME), ANDROID_BT, and ANDROID_JAR; see README')
jdk=Path(jdk_env)/'bin'
bt=Path(bt_env).resolve()
sdk=Path(jar_env).resolve()
def run(*a):subprocess.run([str(v) for v in a],check=True)
def java(*a):run(jdk/'java.exe',*a)
for lib,digest in [('service','a665e4af4638924047f5d5cb610553e15bc2c0ea2ce64a27afb6dee257ff014c'),('interface','4e0b76d6050be1d3dc0d35525180ad7d9b60a47fd8d8fe1d18c2bdc840be9ddb')]:
 aar=Path(lib+'.aar')
 if not aar.exists():urllib.request.urlretrieve(f'https://repo.maven.apache.org/maven2/io/github/libxposed/{lib}/102.0.0/{lib}-102.0.0.aar',aar)
 if hashlib.sha256(aar.read_bytes()).hexdigest()!=digest:sys.exit("libxposed checksum mismatch")
 with zipfile.ZipFile(aar) as z:Path(lib+'.jar').write_bytes(z.read('classes.jar'))
if not Path('r8.jar').exists():urllib.request.urlretrieve('https://dl.google.com/dl/android/maven2/com/android/tools/r8/8.9.35/r8-8.9.35.jar','r8.jar')
if hashlib.sha256(Path('r8.jar').read_bytes()).hexdigest()!='204b2fc2b0f4e888dc0ef748b58090def1bf4185068d36abbb94841dbc7107a8':sys.exit('D8 checksum mismatch')
d=Path('out');d.mkdir(exist_ok=True)
if not Path('api.aar').exists():
 urllib.request.urlretrieve('https://repo.maven.apache.org/maven2/io/github/libxposed/api/102.0.0/api-102.0.0.aar','api.aar')
if hashlib.sha256(Path('api.aar').read_bytes()).hexdigest()!='423484a6e1807e7a423c4b88fcd8176d104318259d91791877fed88fe91479d0':sys.exit("libxposed checksum mismatch")
with zipfile.ZipFile('api.aar') as z:Path('classes.jar').write_bytes(z.read('classes.jar'))
if not Path('key.jks').exists():
 Path('pw').write_text(secrets.token_hex(22))
 run(jdk/'keytool.exe','-genkeypair','-keystore','key.jks','-storepass:file','pw','-keypass:file','pw','-alias','local','-keyalg','RSA','-keysize',3072,'-validity',5000,'-dname','CN=Qianmo Privacy Test Lab')
classes=d/'classes';classes.mkdir(exist_ok=True)
for path in classes.rglob('*.class'):path.unlink()
run(bt/'aapt2.exe','compile','--dir','src/res','-o',d/'res.zip')
run(bt/'aapt2.exe','link','-I',sdk,'-A','src/assets','--manifest','src/AndroidManifest.xml','-o',d/'base.apk',d/'res.zip')
run(jdk/'javac.exe','-encoding','UTF-8','--release','8','-classpath',str(sdk)+';classes.jar;service.jar;interface.jar','-d',classes,*Path('src').glob('*.java'))
run(jdk/'jar.exe','cf',d/'app.jar','-C',classes,'.')
java('-cp','r8.jar','com.android.tools.r8.D8','--release','--min-api','30','--lib',sdk,'--classpath','classes.jar','--output',d,d/'app.jar','interface.jar','service.jar')
with zipfile.ZipFile(d/'base.apk','a') as z:
 z.write(d/'classes.dex','classes.dex')
 for p in Path('src/META-INF/xposed').glob('*'):z.write(p,p.relative_to('src').as_posix())
run(bt/'zipalign.exe','-f','4',d/'base.apk',d/'aligned.apk')
java('-jar',bt/'lib/apksigner.jar','sign','--ks','key.jks','--ks-pass','file:pw','--out','QianmoPrivacy.apk',d/'aligned.apk')
java('-jar',bt/'lib/apksigner.jar','verify','--print-certs','QianmoPrivacy.apk')


