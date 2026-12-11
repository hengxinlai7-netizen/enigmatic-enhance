"""Recompress PNGs only when decoded pixels and all texture dimensions are unchanged."""
from io import BytesIO
from pathlib import Path
import json
from PIL import Image

repo = Path(__file__).resolve().parents[1]
root = repo / 'src/main/resources/assets/enigmaticenhance'
changes = []
for path in sorted(root.rglob('*.png')):
    original = path.read_bytes()
    with Image.open(BytesIO(original)) as image:
        if image.info or getattr(image, 'is_animated', False):
            continue  # Preserve ancillary color/animation metadata verbatim.
        encoded = BytesIO()
        image.save(encoded, format='PNG', optimize=True, compress_level=9)
        candidate = encoded.getvalue()
        if len(candidate) >= len(original):
            continue
        with Image.open(BytesIO(candidate)) as trial:
            assert image.mode == trial.mode and image.size == trial.size
            assert image.tobytes() == trial.tobytes(), path
        path.write_bytes(candidate)
        changes.append({'path': path.relative_to(repo).as_posix(), 'before': len(original), 'after': len(candidate)})
output = repo.parent / '_enh_opt_4183a' / 'texture-optimization.json'
output.write_text(json.dumps(changes, ensure_ascii=False, indent=2), encoding='utf-8')
print('Losslessly recompressed', len(changes), 'textures; saved', sum(x['before'] - x['after'] for x in changes), 'bytes')
