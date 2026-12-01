<!--
SPDX-FileCopyrightText: 2026 Jonah Aragon
SPDX-License-Identifier: MIT
-->

# CI secrets (1Password)

CI secrets live in the `verified-apps-ci` 1Password vault. Workflows read them
with [`load-secrets-action`](https://github.com/1Password/load-secrets-action)
(or `op read`, for the Play service account key), authenticated by a
[service account](https://www.1password.dev/service-accounts) whose token is the
`OP_SERVICE_ACCOUNT_TOKEN` GitHub Actions secret. The Codeberg mirror's deploy
key is the one exception: it stays a plain `ACTIONS_SSH_KEY` GitHub secret,
since it's GitHub-specific and not part of this store.

## Inventory

| Item | Fields | Consumed by |
| --- | --- | --- |
| `android-signing` | `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD` | `release.yml` (GitHub APK signing) |
| `google-play` | `PLAY_UPLOAD_KEYSTORE_BASE64`, `PLAY_UPLOAD_KEYSTORE_PASSWORD`, `PLAY_UPLOAD_KEY_ALIAS`, `PLAY_UPLOAD_KEY_PASSWORD` | `release-play.yml` (Play App Bundle signing) |
| `google-play` | `PLAY_SERVICE_ACCOUNT_JSON` | `play-upload.yml` (Play upload) |
| `codeberg` | `CB_SYNC_TOKEN` | `sync-releases.yml` |

Field labels are the exact env var names the build expects. Fields sit at the
top level of the item, not in a section, so a reference is
`op://verified-apps-ci/<item>/<FIELD>`.

## Service account

The service account has read-only access to the `verified-apps-ci` vault and
nothing else. A service account's vault access can't be changed after it is
created, so widening it means creating a new one.

## Editing

Edit the item in the 1Password app. For a keystore:

```sh
op item edit android-signing --vault verified-apps-ci \
  "ANDROID_KEYSTORE_BASE64[concealed]=$(base64 -i release.keystore)"
```

## Adding a secret

1. Add the field to the relevant item (or create a new item in the vault).
2. Add its `op://` reference to the workflow's load step.
3. Update the inventory table above.

## Self-hosted / non-GitHub runners

Provide the token as the `OP_SERVICE_ACCOUNT_TOKEN` secret. The runner must be
able to run the 1Password actions. Nothing else is GitHub-specific except `github.token`, which GitHub-compatible runners supply.

## Rotating

- **A value:** edit it in 1Password and revoke the old value at its issuer.
- **The Play upload keystore:** also update the pinned `PLAY_UPLOAD_CERT_SHA256`
  fingerprint in [`release-play.yml`](../.github/workflows/release-play.yml)
  (from `keytool -list -v -keystore <keystore>`, the certificate's SHA-256
  line), and register the new upload key with Google Play beforehand.
- **The service account token:** rotate it in 1Password and update the
  `OP_SERVICE_ACCOUNT_TOKEN` GitHub secret.
