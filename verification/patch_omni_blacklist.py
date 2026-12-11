from pathlib import Path
import hashlib
import zipfile

workspace = Path(__file__).resolve().parents[1]
source_jar = Path(r"C:\Users\hengx\Desktop\enigmaticenhance-4.18.4.jar")
build_jar = workspace / "build" / "libs" / "enigmaticenhance-4.18.4.jar"
output_jar = workspace / "build" / "libs" / "enigmaticenhance-4.18.4-optimized.jar"
default_config = workspace / "src" / "main" / "resources" / "defaultconfigs" / "enigmaticenhance-common.toml"
replacements = {
    "com/hengx/enigmaticenhance/RingConfig.class",
    "com/hengx/enigmaticenhance/OmniAttributeApplier.class",
    "com/hengx/enigmaticenhance/AutoSmeltHandler.class",
    "com/hengx/enigmaticenhance/BagHudEffects.class",
    "com/hengx/enigmaticenhance/ExecutionDamage.class",
    "com/hengx/enigmaticenhance/FeatureOptimizationSelfTest.class",
    "com/hengx/enigmaticenhance/DamageLock.class",
    "enigmaticenhance.mixins.json",
    "defaultconfigs/enigmaticenhance-common.toml",
}
deletions = {
    "com/hengx/enigmaticenhance/mixin/ExecutionBypassMixin.class",
    "com/hengx/enigmaticenhance/mixin/DamageLockSetHealthMixin.class",
    "com/hengx/enigmaticenhance/mixin/SynchedEntityDataHealthMixin.class",
    "com/hengx/enigmaticenhance/HealthDataGuard.class",
}

with zipfile.ZipFile(source_jar, "r") as original, zipfile.ZipFile(build_jar, "r") as built:
    original_names = set(original.namelist())
    built_names = set(built.namelist())
    replacements.update({
        "com/hengx/enigmaticenhance/RingConfig$OmniBlacklistSnapshot.class",
        "com/hengx/enigmaticenhance/AutoSmeltHandler$SmeltingProducts.class",
    })
    missing = replacements - built_names
    if missing:
        raise RuntimeError(f"Missing replacement entries in build JAR: {sorted(missing)}")
    data = {
        name: (default_config.read_bytes() if name.endswith(".toml") else built.read(name))
        for name in replacements
    }
    with zipfile.ZipFile(output_jar, "w") as output:
        for info in original.infolist():
            if info.filename in deletions:
                continue
            output.writestr(info, data.get(info.filename, original.read(info.filename)))
        for name in sorted(replacements - original_names):
            output.writestr(name, data[name], compress_type=zipfile.ZIP_DEFLATED)

with zipfile.ZipFile(source_jar, "r") as original, zipfile.ZipFile(output_jar, "r") as result:
    bad_entry = result.testzip()
    if bad_entry:
        raise RuntimeError(f"Corrupt ZIP entry: {bad_entry}")
    names = set(result.namelist())
    if names & deletions:
        raise RuntimeError(f"Removed Mixin classes remain in output: {sorted(names & deletions)}")
    if not deletions <= original_names:
        raise RuntimeError("One or more intended removals were not present in original JAR")
    expected_changed = replacements | deletions
    changed = {
        name for name in original.namelist()
        if name not in deletions and result.read(name) != original.read(name)
    } | (names - original_names)
    if changed != replacements:
        raise RuntimeError(f"Unexpected modified entries: {sorted(changed ^ replacements)}")
    manifest = result.read("META-INF/MANIFEST.MF").decode("utf-8", "replace")
    if "Implementation-Version: 4.18.4" not in manifest:
        raise RuntimeError("Unexpected implementation version in output JAR")
    config = result.read("defaultconfigs/enigmaticenhance-common.toml").decode("utf-8")
    if "attributeBlacklist = []" not in config:
        raise RuntimeError("Bundled default config is missing attributeBlacklist")
    mixins = result.read("enigmaticenhance.mixins.json").decode("utf-8")
    if "DamageLockSetHealthMixin" in mixins or "SynchedEntityDataHealthMixin" in mixins:
        raise RuntimeError("Removed health Mixin is still registered")
    print(f"Output: {output_jar}")
    print(f"Size: {output_jar.stat().st_size}")
    print(f"Entries: {len(names)} (removed {len(original_names - names)})")
    print(f"Changed entries: {len(changed)}")
    print(f"SHA-256: {hashlib.sha256(output_jar.read_bytes()).hexdigest()}")
    print("ZIP integrity: OK")
    print("Version: 4.18.4")
    print("Blacklist config key: present")
    print("Requested entity health Mixins: absent")
