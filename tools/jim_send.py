#!/usr/bin/env python3
"""
Jim Praise Instru - fandefasana hafatra amin'ny utilisateurs rehetra (administrateur ihany).

Ny fichier service-account.json dia TSY tokony ho ao amin'ny repo na APK. Tehirizo ao amin'ny
appareil-nao ihany (ohatra ~/.jim_admin/service-account.json), tsy hizara.

Fampiasana (Termux):
  pip install requests google-auth
  python jim_send.py --type update --title "Version vaovao" --body "Azafady alaivo..." --url https://...
Karazana: update | important | news | admin
"""
import argparse, json, os, sys, time, uuid
import requests
from google.oauth2 import service_account
from google.auth.transport.requests import Request

KEY = os.environ.get("JIM_FCM_KEY", os.path.expanduser("~/.jim_admin/service-account.json"))
TOPIC = "all"
TYPES = {"update", "important", "news", "admin"}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--type", default="news", choices=sorted(TYPES))
    ap.add_argument("--title", required=True)
    ap.add_argument("--body", required=True)
    ap.add_argument("--url", default="")
    ap.add_argument("--yes", action="store_true", help="aza manontany fanamafisana")
    a = ap.parse_args()

    if a.url and not a.url.startswith("https://"):
        sys.exit("Ny rohy (url) dia tsy maintsy manomboka amin'ny https://")
    if not os.path.exists(KEY):
        sys.exit(f"Tsy hita ny {KEY}. Ampio ny service-account.json (avy amin'ny Firebase) ao.")

    creds = service_account.Credentials.from_service_account_file(
        KEY, scopes=["https://www.googleapis.com/auth/firebase.messaging"]
    )
    creds.refresh(Request())
    project = json.load(open(KEY))["project_id"]

    print(f"\n[{a.type}] {a.title}\n{a.body}\n{a.url}\n=> mankany amin'ny utilisateurs rehetra")
    if not a.yes and input("Alefa? (y/n) ").strip().lower() != "y":
        sys.exit("Foana.")

    msg = {
        "message": {
            "topic": TOPIC,
            # data-only: mandalo ao amin'ny JimMessagingService foana (historique + badge)
            "data": {
                "id": uuid.uuid4().hex,
                "type": a.type,
                "title": a.title,
                "body": a.body,
                "url": a.url,
                "ts": str(int(time.time() * 1000)),
            },
            "android": {"priority": "HIGH", "ttl": "604800s"},
        }
    }
    r = requests.post(
        f"https://fcm.googleapis.com/v1/projects/{project}/messages:send",
        headers={"Authorization": f"Bearer {creds.token}"},
        json=msg,
        timeout=30,
    )
    print(r.status_code, r.text)
    sys.exit(0 if r.ok else 1)


if __name__ == "__main__":
    main()
