from pathlib import Path
import json
import zipfile
import hashlib

repo = Path(__file__).resolve().parents[1]
version = '4.18.4'
jar_path = repo / 'build' / 'libs' / f'enigmaticenhance-{version}.jar'
with zipfile.ZipFile(jar_path) as jar:
    assert jar.testzip() is None
    book = json.loads(jar.read('data/enigmaticenhance/patchouli_books/bedtime_reading/book.json'))
    recipe = json.loads(jar.read('data/enigmaticenhance/recipes/bedtime_reading.json'))
    assert book['dont_generate_book'] is True
    assert book['custom_book_item'] == 'enigmaticenhance:bedtime_reading'
    assert 'creative_tab' not in book
    assert recipe['result'] == {'item': 'enigmaticenhance:bedtime_reading', 'count': 1}
    assert {entry['item'] for entry in recipe['ingredients']} == {'minecraft:book', 'enigmaticaddons:pure_heart'}
    manifest = jar.read('META-INF/MANIFEST.MF').decode('utf-8')
    mods = jar.read('META-INF/mods.toml').decode('utf-8')
    assert f'Implementation-Version: {version}' in manifest
    assert f'version="{version}"' in mods
    print('PASS canonical bedtime book, original crafting recipe, manifest and mods.toml version')
config = (repo / 'src/main/java/com/hengx/enigmaticenhance/RingConfig.java').read_text(encoding='utf-8')
assert '.define("debugLog", false)' in config
assert '.define("logStartupLine", false)' in config
print('PASS debugLog=false and logStartupLine=false defaults')
print('SHA256=' + hashlib.sha256(jar_path.read_bytes()).hexdigest().upper())
print('SIZE=' + str(jar_path.stat().st_size))
