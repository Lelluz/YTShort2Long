"""Validate the tagged Android build and stage the public download assets."""

import argparse
import hashlib
import json
from pathlib import Path
import re
import shutil


TAG_PATTERN = re.compile(r"v(?:0|[1-9]\d*)\.(?:0|[1-9]\d*)\.(?:0|[1-9]\d*)(?:-[0-9A-Za-z]+(?:[.-][0-9A-Za-z]+)*)?")


def stage_release(metadata_path: Path, tag: str, destination: Path) -> None:
    if not TAG_PATTERN.fullmatch(tag):
        raise ValueError("Use a version tag such as v1.0.4 or v1.0.4-beta.1")
    metadata = json.loads(metadata_path.read_text(encoding="utf-8"))
    if metadata.get("variantName") != "release":
        raise ValueError("Only the release variant can be published")
    elements = metadata.get("elements", [])
    if len(elements) != 1:
        raise ValueError("Expected exactly one universal release APK")
    element = elements[0]
    if element.get("filters"):
        raise ValueError("Expected a universal APK without device-specific filters")
    if element.get("versionName") != tag[1:]:
        raise ValueError("Tag must match versionName in the compiled APK")
    version_code = element.get("versionCode")
    if type(version_code) is not int or version_code <= 0:
        raise ValueError("The compiled APK must have a positive versionCode")
    if element.get("outputFile") != "app-release.apk":
        raise ValueError("Expected app-release.apk from the signed release build")
    source = metadata_path.parent / "app-release.apk"
    if not source.is_file() or source.stat().st_size == 0:
        raise ValueError("The release APK is missing or empty")
    destination.mkdir(parents=True, exist_ok=True)
    apk = destination / "YTShort2Long.apk"
    shutil.copyfile(source, apk)
    with apk.open("rb") as stream:
        digest = hashlib.file_digest(stream, "sha256").hexdigest()
    (destination / "YTShort2Long.apk.sha256").write_text(
        f"{digest}  {apk.name}\n", encoding="utf-8"
    )


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--tag", required=True)
    parser.add_argument(
        "--metadata", type=Path,
        default=Path("app/build/outputs/apk/release/output-metadata.json"),
    )
    parser.add_argument("--destination", type=Path, default=Path("release-assets"))
    args = parser.parse_args()
    try:
        stage_release(args.metadata, args.tag, args.destination)
    except (ValueError, OSError) as error:
        parser.exit(1, f"Release validation failed: {error}\n")


if __name__ == "__main__":
    main()
