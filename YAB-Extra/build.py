"""Build against the local, unmodified 26.4.1 instance. Python 3.9+, JDK 25."""
import json, os, subprocess, zipfile
from pathlib import Path

BASE = Path(__file__).resolve().parent
ROOT = BASE.parent
BUILD = BASE / 'build'
JAVA = Path(os.environ.get('YAB_JDK', Path(os.environ['APPDATA'])/'.minecraft/runtime/java-runtime-epsilon'))/'bin'
MOD = 'yab_extra'
VERSION = '1.4.0'
NAME = f'yab-extra-{VERSION}+mc26.4.1.jar'
YAB_ID = 'yet-another-minecraft-bingo'
SUPPORTED_YAB = ('3.0.0', '3.0.1')
YAB_RANGE = f'>={SUPPORTED_YAB[0]} <={SUPPORTED_YAB[1]}'
GAME = ROOT/'Yet Another Bingo.jar'

def find_yab():
    override = os.environ.get('YAB_JAR')
    paths = [Path(override).resolve()] if override else (ROOT/'mods').glob('*.jar')
    found = []
    for path in paths:
        with zipfile.ZipFile(path) as jar:
            if 'fabric.mod.json' not in jar.namelist():
                continue
            meta = json.loads(jar.read('fabric.mod.json'))
            if meta.get('id') == YAB_ID:
                found.append((path, meta))
    if len(found) != 1:
        raise RuntimeError(f'Expected one YAB mod, found {len(found)}. Set YAB_JAR to select a file.')
    path, meta = found[0]
    version = meta['version'].split('+', 1)[0]
    if version not in SUPPORTED_YAB:
        raise RuntimeError(f'Unsupported YAB {version}. Expected one of {SUPPORTED_YAB}.')
    apis = [j['file'] for j in meta.get('jars', []) if Path(j['file']).match('bingo-api-*.jar')]
    if len(apis) != 1:
        raise RuntimeError(f'Expected one embedded bingo-api in {path.name}, found {apis}')
    return path, version, apis[0]

YAB, YAB_VERSION, API_PATH = find_yab()

def classpath():
    paths = [GAME]
    for lib in json.loads(GAME.with_suffix('.json').read_text(encoding='utf-8-sig'))['libraries']:
        name = lib['name'].split(':')
        rel = lib.get('downloads',{}).get('artifact',{}).get('path')
        if not rel:
            group, artifact, version = name
            rel = f"{group.replace('.', '/')}/{artifact}/{version}/{artifact}-{version}.jar"
        path = ROOT.parent.parent/'libraries'/rel
        if path.is_file() and (len(name)==3 or name[-1]=='natives-windows'):
            paths.append(path)
    return paths

def compile_java(src, out, cp):
    out.mkdir(parents=True, exist_ok=True)
    argfile = BUILD/'javac.args'
    argfile.write_text('-classpath "'+';'.join(p.as_posix() for p in cp)+'"',encoding='utf-8')
    subprocess.run([JAVA/'javac.exe','-encoding','UTF-8','-proc:none','--release','25',
                    '@'+str(argfile),'-d',out,*sorted(src.glob('*.java'))],check=True)

def dumps(obj):
    return json.dumps(obj,ensure_ascii=False,indent=2)+'\n'

def mixed_groups(pool):
    families = json.loads((BASE/'groups.json').read_text(encoding='utf8'))
    ids = {task for tier in pool.values() for task in tier}
    groups, seen = [], set()
    for family, keys in families.items():
        if not isinstance(keys, list) or len(keys) < 2:
            raise ValueError(f'{family}: a group must have at least two tasks')
        group = [f'{MOD}:{key}' for key in keys]
        for task in group:
            if task not in ids or task in seen:
                raise ValueError(f'{family}: unknown or repeated task {task}')
            seen.add(task)
        groups.append(group)
    return groups

def build():
    BUILD.mkdir(exist_ok=True)
    api = BUILD/'api.jar'
    with zipfile.ZipFile(YAB) as z:
        api.write_bytes(z.read(API_PATH))
    print(f'Building against {YAB.name} ({API_PATH})')
    out = BUILD/'classes'
    cp = classpath()
    # Fabric Loader bundles MixinExtras. Use its copy at compile time only.
    extras = BUILD/'mixinextras.jar'
    with zipfile.ZipFile(next(p for p in cp if p.name.startswith('fabric-loader-'))) as loader:
        extras.write_bytes(loader.read(next(n for n in loader.namelist() if n.startswith('META-INF/jars/mixinextras-'))))
    # The interaction event is part of YAB's existing Fabric API dependency.
    with zipfile.ZipFile(next((ROOT/'mods').glob('fabric-api-*.jar'))) as fabric:
        for module in ('fabric-api-base','fabric-events-interaction-v0'):
            path = BUILD/(module+'.jar')
            path.write_bytes(fabric.read(next(n for n in fabric.namelist()
                if n.startswith('META-INF/jars/'+module+'-') and n.endswith('.jar'))))
            cp.append(path)
    compile_java(BASE/'src',out,cp+[api,extras])
    entries = {p.relative_to(out).as_posix():p.read_bytes() for p in out.rglob('*.class')}
    entries['fabric.mod.json'] = dumps(dict(schemaVersion=1,id=MOD,version=VERSION,
        name='YAB Extra | 棋盘奇遇', environment='*', mixins=['yab_extra.mixins.json'],
        entrypoints={'main':['local.yabextra.Mining']},
        depends={'minecraft':'26.4.1','java':'>=25','fabricloader':'>=0.20.1','fabric-api':'*',
                 YAB_ID:YAB_RANGE}))
    entries['yab_extra.mixins.json'] = dumps(dict(required=True,package='local.yabextra.mixin',
        compatibilityLevel='JAVA_25',mixins=['PlayerMixin','ComposterMixin','CombatAccess',
            'CampfireMixin','MilkMixin','FrameMixin','SnowballMixin','LeashMixin',
            'MenuMixin','BrewMixin','GrindMixin','CombatMixin','DamageCommandMixin','CamelMixin'],
        injectors={'defaultRequire':1}))
    pool = {t:[] for t in 'SABCD'}
    mining = []
    prefix = 'data/yab_extra/'
    crops = 'wheat carrot potato beetroot pumpkin melon_slice sweet_berries glow_berries'.split()
    def manual(keys):
        return {k:dict(trigger='minecraft:impossible') for k in keys}
    entries[prefix+'advancement/internal/crops.json']=dumps(dict(criteria=manual(crops)))
    listing = ['| 难度 | 棋盘名称 | 条件（同一玩家） | ID |','|---|---|---|---|']
    source = (BASE/'src/Tasks.java').read_text(encoding='utf8')
    with zipfile.ZipFile(GAME) as game:
        files = set(game.namelist())
    for row in (BASE/'tasks.tsv').read_text(encoding='utf-8').splitlines():
        if not row or row.startswith('#'): continue
        tier, key, icon, title, desc, rule = row.split('\t')
        assert 'assets/minecraft/items/'+icon+'.json' in files, icon
        assert all('yab_extra:'+key not in group for group in pool.values())
        pool[tier].append('yab_extra:'+key)
        listing.append(f'| {tier} | {title} | {desc} | `yab_extra:{key}` |')
        if rule=='no_mine':
            assert key.startswith('no_mine_')
            mining.append(MOD+':'+key)
            tracker='internal/mined_'+key.removeprefix('no_mine_')
            entries[prefix+'advancement/'+tracker+'.json']=dumps(dict(criteria=manual(['done'])))
            entries[prefix+YAB_ID+'/objectives/'+key+'.json']=dumps(dict(
                type='inverse', permanent=True,
                display=dict(item='minecraft:'+icon,name=title,lore=[desc],decoration='FORBIDDEN'),
                objective=dict(type='advancement',advancement=MOD+':'+tracker)))
            continue
        display = dict(icon=dict(id='minecraft:'+icon),title=title,description=desc,
                       show_toast=False,announce_to_chat=False,hidden=True)
        if rule=='manual':
            assert '"'+key+'"' in source,key
            criteria = manual(['done'])
        elif rule=='compost':
            criteria = manual(['first','second','third'])
        elif rule=='damage':
            criteria = manual([f'hp_{n}' for n in range(100,1001,100)])
        elif rule.startswith('loot '):
            table = 'chests/'+rule.split()[1]
            assert 'data/minecraft/loot_table/'+table+'.json' in files
            criteria = dict(done=dict(trigger='minecraft:player_generates_container_loot',
                                      conditions=dict(loot_tables='minecraft:'+table)))
        else:
            kind,*targets = rule.split()
            criteria={}
            for target in targets:
                if kind=='eat':
                    assert 'assets/minecraft/items/'+target+'.json' in files,target
                    criteria[target] = dict(trigger='minecraft:consume_item',
                        conditions=dict(item=dict(items='minecraft:'+target)))
                else:
                    trigger, param = {'kill':('player_killed_entity','entity'),'breed':('bred_animals','child')}[kind]
                    criteria[target] = dict(trigger='minecraft:'+trigger, conditions={param:
                        dict(type='minecraft:entity_properties',entity='this',predicate={'minecraft:entity_type':'minecraft:'+target})})
        adv = dict(parent='minecraft:adventure/root',display=display,criteria=criteria,
                   requirements=[[k] for k in criteria])
        entries[prefix+'advancement/'+key+'.json']=dumps(adv)
    assert [len(pool[t]) for t in 'SABCD']==[6,14,21,16,18]
    tiers = prefix+'yet-another-minecraft-bingo/tierlists/'
    # Inverse squares start satisfied. Keep at most one mining ban even on +yab_extra.
    entries[tiers+'yab_extra.tierlist.json']=dumps(dict(pool,groups=[mining]))
    balance = {t:[] for t in pool}
    balance['groups'] = mixed_groups(pool)
    assert not any(set(g).intersection(mining) for g in balance['groups'])
    entries[tiers+'yab_extra_groups.tierlist.json']=dumps(balance)
    (BASE/'TASKS.md').write_text('# 棋盘奇遇任务表\n\n'+'\n'.join(listing)+'\n',encoding='utf8')
    with zipfile.ZipFile(BUILD/NAME,'w',compression=zipfile.ZIP_DEFLATED) as jar:
        for key,value in entries.items(): jar.writestr(key,value)
    print(NAME,{k:len(v) for k,v in pool.items()})

if __name__=='__main__': build()
