# Windows release packaging

The `Windows Release` workflow builds a portable app-image ZIP, a per-user EXE installer, and an unsigned Store MSIX. The app-image bundles its Java runtime, so testers do not need Java installed.

## GitHub repository variables

Set these under **Settings → Secrets and variables → Actions → Variables** using the values shown for the app in Microsoft Partner Center:

| Variable | Partner Center value |
| --- | --- |
| `MSIX_IDENTITY_NAME` | Package/Identity/Name (`MekkiSeghier.TypeCommand`) |
| `MSIX_PUBLISHER` | Package/Identity/Publisher (`CN=19218E8E-5389-4F98-AD20-EB59BD8C71B1`) |
| `MSIX_PUBLISHER_DISPLAY_NAME` | Package/Properties/PublisherDisplayName (`Mekki Seghier`) |
| `MSIX_DISPLAY_NAME` | Store display name (`Type & Command`) |
| `MSIX_VERSION` | Optional; four-part version such as `1.0.1.0`. If unset, the workflow derives it from the release version. |

The workflow currently includes the supplied identity and publisher as defaults, so it can create an MSIX before repository variables are configured. Replace those defaults with the current Partner Center values if the product identity changes.

## Upload to Microsoft Store

1. Run the **Windows Release** workflow manually or push a `v*` tag.
2. Download `TypeAndCommand-MicrosoftStore-x64.msix` from the workflow's artifacts, or from the attached GitHub Release for a tag build.
3. In Partner Center, open the app submission and upload the `.msix` package. Do not upload the optional signed sideload-test package.
4. Review package validation and complete the Store submission. Partner Center signs the Store package during ingestion.

The manifest requests `runFullTrust` because this desktop app uses Win32 focus-safe keyboard input and local loopback app bridges. Mention these desktop capabilities in the Store certification notes and explain that the capability is limited to the app's documented functionality.

## Optional sideload signing

To create a separate signed test package, configure the Actions secrets `MSIX_SIGNING_CERT_BASE64` (base64-encoded PFX) and, if the PFX is password-protected, `MSIX_SIGNING_CERT_PASSWORD`. This produces `TypeAndCommand-MicrosoftStore-Sideload-signed-x64.msix`; the Store upload remains unsigned.
