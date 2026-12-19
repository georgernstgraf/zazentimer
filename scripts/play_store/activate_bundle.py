"""Activate a versionCode on a Google Play track.

Defaults to the ``production`` track. Use ``--track`` to target another track
(e.g. ``--track alpha``) if it is still configured in the Play Console.
"""

import argparse
import os
import sys
import re
from google.oauth2 import service_account
from googleapiclient.discovery import build
from googleapiclient.errors import HttpError

def get_package_name():
    gradle_path = os.path.join(os.path.dirname(__file__), "../../app/build.gradle.kts")
    if not os.path.exists(gradle_path):
        return "at.priv.graf.zazentimer"
    with open(gradle_path, "r") as f:
        content = f.read()
        match = re.search(r'(namespace|applicationId)\s*=\s*"([^"]+)"', content)
        if match:
            return match.group(2)
    return "at.priv.graf.zazentimer"

def get_version_name(version_code):
    gradle_path = os.path.join(os.path.dirname(__file__), "../../app/build.gradle.kts")
    if not os.path.exists(gradle_path):
        return None
    with open(gradle_path, "r") as f:
        content = f.read()
    code_match = re.search(r'versionCode\s*=\s*(\d+)', content)
    name_match = re.search(r'versionName\s*=\s*"([^"]+)"', content)
    if code_match and name_match and int(code_match.group(1)) == int(version_code):
        return name_match.group(1)
    return None

def activate_bundle(version_code, track_name='production'):
    script_dir = os.path.dirname(os.path.abspath(__file__))
    key_path = os.path.join(script_dir, "../../google/play-api-key.json")
    package_name = get_package_name()

    if not os.path.exists(key_path):
        print(f"Error: Key not found at {key_path}")
        sys.exit(1)

    scopes = ['https://www.googleapis.com/auth/androidpublisher']
    credentials = service_account.Credentials.from_service_account_file(key_path, scopes=scopes)
    service = build('androidpublisher', 'v3', credentials=credentials)

    # 1. Create a new edit
    edit_request = service.edits().insert(packageName=package_name, body={})
    edit = edit_request.execute()
    edit_id = edit['id']

    # 2. Get the track
    try:
        track = service.edits().tracks().get(
            packageName=package_name,
            editId=edit_id,
            track=track_name
        ).execute()
    except HttpError as e:
        status = e.resp.status
        content = e.content.decode('utf-8', errors='replace') if e.content else str(e)
        print(f"Error: Could not read track '{track_name}' for {package_name} (HTTP {status}).")
        print(content)
        if status == 404 or 'track' in content.lower():
            print(
                f"Manual step required: track '{track_name}' is not configured in the Play Console. "
                f"Open Google Play Console -> your app -> Test and release -> '{track_name}', "
                "create/activate the track (and add a tester list if it requires one), then re-run this script."
            )
        else:
            print(
                f"Manual step: verify the service account has Android Publisher API access and that "
                f"track '{track_name}' exists in the Play Console."
            )
        sys.exit(2)

    releases = track.get('releases', [])
    version_name = get_version_name(version_code)
    if not releases:
        print(f"No releases found in track {track_name}. Creating a new one.")
        release = {
            'status': 'completed',
            'versionCodes': [str(version_code)]
        }
    else:
        # Update the latest release in the track
        release = releases[0]
        release['versionCodes'] = [str(version_code)]
        release['status'] = 'completed'
        print(f"Updating release {release.get('name')} in track {track_name} with version {version_code}")
    if version_name:
        release['name'] = f"{version_code} ({version_name})"

    # 3. Update the track in the edit
    service.edits().tracks().update(
        packageName=package_name,
        editId=edit_id,
        track=track_name,
        body={'track': track_name, 'releases': [release]}
    ).execute()

    # 4. Commit the changes
    service.edits().commit(packageName=package_name, editId=edit_id).execute()
    print(f"Successfully activated version {version_code} in track {track_name} for {package_name}.")

if __name__ == "__main__":
    parser = argparse.ArgumentParser(description="Activate a versionCode on a Play track.")
    parser.add_argument(
        "version_code",
        nargs="?",
        default="3000300",
        help="versionCode to activate (default: 3000300)",
    )
    parser.add_argument(
        "--track",
        default="production",
        help="Play track to update (default: production)",
    )
    args = parser.parse_args()

    try:
        activate_bundle(int(args.version_code), args.track)
    except HttpError as e:
        content = e.content.decode('utf-8', errors='replace') if e.content else str(e)
        print(f"Error: Play API request failed (HTTP {e.resp.status}): {content}")
        sys.exit(1)
    except Exception as e:
        print(f"Error: {e}")
        sys.exit(1)
