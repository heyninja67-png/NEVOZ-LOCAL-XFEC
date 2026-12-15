#!/usr/bin/env python3
"""Register the Flutter module's generated AAR in the xbuild Android manifest."""
from __future__ import annotations

import argparse
from pathlib import Path

import yaml


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--repo", type=Path, required=True, help="Flutter generated Maven repository")
    parser.add_argument("--manifest", type=Path, required=True, help="xbuild engine manifest.yaml")
    args = parser.parse_args()

    repo = args.repo.resolve()
    manifest_path = args.manifest.resolve()
    poms = sorted(repo.glob("**/flutter_release-*.pom"))
    if len(poms) != 1:
        raise SystemExit(
            f"Expected exactly one Flutter release AAR POM under {repo}; found {len(poms)}"
        )

    relative = poms[0].relative_to(repo)
    parts = relative.parts
    if len(parts) < 4:
        raise SystemExit(f"Unexpected Flutter Maven coordinate path: {relative}")
    group = ".".join(parts[:-3])
    artifact = parts[-3]
    version = parts[-2]
    dependency = f"{group}:{artifact}:{version}"

    config = yaml.safe_load(manifest_path.read_text(encoding="utf-8"))
    android = config.setdefault("android", {})
    dependencies = android.setdefault("dependencies", [])
    if dependency not in dependencies:
        dependencies.append(dependency)
    manifest_path.write_text(
        yaml.safe_dump(config, sort_keys=False, allow_unicode=True, width=120),
        encoding="utf-8",
    )
    print(f"Registered Flutter AAR dependency: {dependency}")
    print(f"Flutter Maven repository: {repo}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
