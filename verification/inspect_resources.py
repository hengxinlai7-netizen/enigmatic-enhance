"""Inventory source/JAR resources and evaluate lossless PNG savings in memory."""
from pathlib import Path
from collections import Counter
from io import BytesIO
import json
import zipfile
from PIL import Image

repo = Path(__file__).resolve().parents[1]
root = repo / 'src/main/resources'
asset_root = root / 'assets/enigmaticenhance'
models = sorted((asset_root / 'models').rglob('*.json'))
images = sorted(asset_root.rglob('*.png'))
faces = elements = compressed = proposed = 0
textures = set()
parents = set()
texture_trials = []
for path in models:
    obj = json.loads(path.read_text(encoding='utf-8'))
    elements += len(obj.get('elements', []))
    faces += sum(len(element.get('faces', {})) for element in obj.get('elements', []))
    textures.update(v for v in obj.get('textures', {}).values() if not v.startswith('#'))
    if 'parent' in obj:
        parents.add(obj['parent'])
    for override in obj.get('overrides', []):
        rid = override['model']
        if rid.startswith('enigmaticenhance:'):
            candidate = asset_root / 'models' / (rid.split(':', 1)[1] + '.json')
            assert candidate.is_file(), (path, rid)
for rid in textures:
    if rid.startswith('enigmaticenhance:'):
        candidate = asset_root / 'textures' / (rid.split(':', 1)[1] + '.png')
        assert candidate.is_file(), rid
for path in images:
    with Image.open(path) as im:
        out = BytesIO()
        im.save(out, format='PNG', optimize=True, compress_level=9)
        raw = out.getvalue()
        with Image.open(BytesIO(raw)) as trial:
            assert im.mode == trial.mode and im.size == trial.size and im.tobytes() == trial.tobytes()
        compressed += path.stat().st_size
        proposed += min(path.stat().st_size, len(raw))
        if len(raw) < path.stat().st_size:
            texture_trials.append({'texture': str(path.relative_to(root)), 'before': path.stat().st_size, 'after': len(raw)})

baseline = Path(r'C:\Users\hengx\Downloads\[神秘遗物增强] enigmaticenhance-4.18.3.jar')
current = repo / 'build/libs/enigmaticenhance-4.18.3a.jar'
with zipfile.ZipFile(baseline) as old, zipfile.ZipFile(current) as new:
    old_names, new_names = set(old.namelist()), set(new.namelist())
    changed = sorted(name for name in old_names & new_names if old.read(name) != new.read(name))
    added = sorted(new_names - old_names)
    removed = sorted(old_names - new_names)
    resource_changes = [name for name in changed if name.startswith(('assets/', 'data/'))]
    manifest = new.read('META-INF/MANIFEST.MF').decode('utf-8')
    mods = new.read('META-INF/mods.toml').decode('utf-8')
    assert 'Implementation-Version: 4.18.3a' in manifest
    assert '4.18.3a' in mods
result = {
    'models': len(models), 'explicit_elements': elements, 'explicit_faces': faces,
    'textures': len(images), 'texture_bytes': compressed,
    'possible_lossless_png_savings_bytes': compressed-proposed,
    'png_trials': texture_trials,
    'jar_changed_entries': changed, 'jar_added_entries': added, 'jar_removed_entries': removed,
    'assets_or_data_changed_entries': resource_changes,
}
out = repo.parent / '_enh_opt_4183a' / 'resource-validation.json'
out.write_text(json.dumps(result, ensure_ascii=False, indent=2), encoding='utf-8')
print(json.dumps({k:v for k,v in result.items() if k not in {'png_trials','jar_changed_entries','jar_added_entries','jar_removed_entries'}}, ensure_ascii=False, indent=2))
print('Resource and manifest validation passed')
