"""Run the bundled GameTest server in an empty temporary instance, without opening a game port."""
from build import *
import argparse,tempfile,shutil
parser = argparse.ArgumentParser()
parser.add_argument('--no-build',action='store_true')
parser.add_argument('--sample',action='store_true',help='Compare 2,000 matching seeds per mixed preset')
args = parser.parse_args()
if not args.no_build:
    build()
with zipfile.ZipFile(BUILD/NAME) as addon:
    meta = json.loads(addon.read('fabric.mod.json'))
    assert meta['depends'][YAB_ID] == YAB_RANGE
    assert meta['version'] == VERSION
    prefix='data/yab_extra/yet-another-minecraft-bingo/tierlists/'
    pool=json.loads(addon.read(prefix+'yab_extra.tierlist.json'))
    groups=json.loads(addon.read(prefix+'yab_extra_groups.tierlist.json'))['groups']
    required=pool.pop('groups')
    bans=[key for tier in pool.values() for key in tier if key.startswith('yab_extra:no_mine_')]
    assert len(bans)==8 and len(required)==1 and set(required[0])==set(bans)
    assert groups==mixed_groups(pool)
    groups+=required
print(f'Testing {NAME} with {YAB.name}')
out = BUILD/'tests'
cp = classpath()
compile_java(BASE/'test',out,cp+[BUILD/'api.jar',BUILD/'classes',YAB])
with tempfile.TemporaryDirectory(prefix='yabcheck-',dir=BUILD,ignore_cleanup_errors=True) as tmp:
    run = Path(tmp)
    (run/'groups.json').write_text(dumps(groups),encoding='utf8')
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
            '-Dyabextra.samples='+('2000' if args.sample else '64'),
            '@launch.args','net.fabricmc.loader.impl.launch.knot.KnotServer'],stdout=f,stderr=f,cwd=run,timeout=150)
    lines=log.read_text(encoding='utf8',errors='replace').splitlines()
    print(f'Log: {log}')
    errors=0
    unexpected=[]
    for line in lines:
        if '/ERROR]' in line:
            errors+=1
            if not ('[ItemStackFactory] Error parsing item component minecraft:' in line
                    and line.endswith(' for item.minecraft.enchanted_book')):
                unexpected.append(line)
        if 'CHECK:' in line or 'AssertionError' in line or ('/ERROR]' in line and errors<=3):
            print(line[:350].encode('ascii','replace').decode())
    if errors:
        print(f'{errors} server error messages in log (showing up to three above).')
    assert not unexpected,unexpected[:3]
    assert any('CHECK: rules passed' in l for l in lines)
    assert any('CHECK: mixed groups passed' in l for l in lines)
    for label in ('mining ban credited to whole team','survival deep iron without drops','mining ban removed for whole team'):
        assert any('CHECK: '+label+' true' in l for l in lines),label
    for key in ('compost','effects_three','creeper_fall','milk','brew','damage'):
        assert any('First got yab_extra:'+key in l for l in lines),key
    assert any('Updated score for team bingo_red: TeamScore(items=' in l and
               int(l.split('TeamScore(items=')[1].split(',')[0])>=6 for l in lines)
    print('PASS: YAB awarded all 6 tested squares to red and revoked the mining square for both teammates.')
    raise SystemExit(r.returncode)
