"""Run the bundled GameTest server in an empty temporary instance, without opening a game port."""
from build import *
import tempfile,shutil,sys
if '--no-build' not in sys.argv:
    build()
with zipfile.ZipFile(BUILD/NAME) as addon:
    meta = json.loads(addon.read('fabric.mod.json'))
    assert meta['depends'][YAB_ID] == YAB_RANGE
    assert meta['version'] == VERSION
print(f'Testing {NAME} with {YAB.name}')
out = BUILD/'tests'
cp = classpath()
compile_java(BASE/'test',out,cp+[BUILD/'api.jar',BUILD/'classes',YAB])
with tempfile.TemporaryDirectory(prefix='yabcheck-',dir=BUILD,ignore_cleanup_errors=True) as tmp:
    run = Path(tmp)
    mods = run/'mods'
    mods.mkdir()
    for mod in (YAB, next((ROOT/'mods').glob('fabric-api-*.jar')), BUILD/NAME):
        shutil.copyfile(mod,mods/mod.name)
    with zipfile.ZipFile(mods/'probe.jar','w') as z:
        z.writestr('fabric.mod.json',dumps(dict(schemaVersion=1,id='yab_test',version='1.0.0',mixins=['check.mixins.json'],entrypoints={'preLaunch':['checks.Start']})))
        z.writestr('check.mixins.json',dumps(dict(required=True,package='checks.mixins',mixins=['Probe'],compatibilityLevel='JAVA_25',injectors=dict(defaultRequire=1))))
        for path in out.rglob('*.class'): z.write(path,path.relative_to(out))
    (run/'launch.args').write_text('-cp "'+';'.join(p.as_posix() for p in cp)+'"',encoding='utf8')
    log=BUILD/f'test-{YAB_VERSION}.log'
    with log.open('wb') as f:
        r=subprocess.run([JAVA/'java.exe','-Xmx1400m','-XX:ActiveProcessorCount=4','--enable-native-access=ALL-UNNAMED',
            '@launch.args','net.fabricmc.loader.impl.launch.knot.KnotServer'],stdout=f,stderr=f,cwd=run,timeout=90)
    lines=log.read_text(encoding='utf8',errors='replace').splitlines()
    for line in lines:
        if any(x in line for x in ('CHECK:', 'ERROR', 'Exception', 'Caused by', 'AssertionError','at knot//checks.')):
            print(line[:350].encode('ascii','replace').decode())
    assert any('CHECK: rules passed' in l for l in lines)
    for key in ('compost','effects_three','creeper_fall'):
        assert any('First got yab_extra:'+key in l for l in lines),key
    assert any('Updated score for team bingo_red: TeamScore(items=3,' in l for l in lines)
    print('PASS: YAB awarded all 3 tested squares to red.')
    raise SystemExit(r.returncode)
