#!/usr/bin/env python3
"""Packages WishYouWere project into a clean ZIP archive for Google AI Studio transfer.
"""

import os
import shutil
import zipfile

ROOT_DIR = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
ZIP_NAME = "WishYouWere_GoogleAIStudio_Source.zip"
ZIP_OUT = os.path.join(ROOT_DIR, ZIP_NAME)
ARTIFACTS_DIR = r"C:\Users\xie_x\AppData\Local\Google\AndroidStudio2026.2.3\projects\wishyouwere.4eaeb6e8\.artifacts\69bda6e3-2a4c-4aa2-9cf1-d23e5cfe804d"

EXCLUDE_DIRS = {
    "build", ".gradle", ".git", ".idea", ".artifacts", "__pycache__", "captures"
}

EXCLUDE_EXTS = {
    ".pyc", ".apk", ".aab", ".keystore"
}

def main():
    print(f"Creating clean project ZIP: {ZIP_OUT}...")
    if os.path.exists(ZIP_OUT):
        os.remove(ZIP_OUT)

    count = 0
    with zipfile.ZipFile(ZIP_OUT, 'w', compression=zipfile.ZIP_DEFLATED) as zf:
        for root, dirs, files in os.walk(ROOT_DIR):
            # Exclude unwanted directories
            dirs[:] = [d for d in dirs if d not in EXCLUDE_DIRS]

            for f in files:
                ext = os.path.splitext(f)[1].lower()
                if ext in EXCLUDE_EXTS or f == ZIP_NAME:
                    continue

                abs_path = os.path.join(root, f)
                rel_path = os.path.relpath(abs_path, ROOT_DIR)

                # Write to zip
                zf.write(abs_path, rel_path)
                count += 1

    size_mb = os.path.getsize(ZIP_OUT) / (1024 * 1024)
    print(f"Successfully created ZIP with {count} files ({size_mb:.2f} MB).")

    if os.path.exists(ARTIFACTS_DIR):
        artifact_zip = os.path.join(ARTIFACTS_DIR, ZIP_NAME)
        shutil.copy(ZIP_OUT, artifact_zip)
        print(f"Copied ZIP to artifacts folder: {artifact_zip}")

if __name__ == "__main__":
    main()
