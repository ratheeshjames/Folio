# Security Policy

Folio is built on a minimal-surface, strictly offline threat model. This document outlines the security boundaries enforced in code and how to report vulnerabilities responsibly.

## Offline-First Threat Model

Folio assumes that **imported `.tex` documents and `.zip` archives are untrusted local inputs**, while maintaining **zero network egress**:

- **No network permissions:** `app/src/main/AndroidManifest.xml` declares no `INTERNET`, `ACCESS_NETWORK_STATE`, or background sync permissions, and sets `android:usesCleartextTraffic="false"`.
- **No external dependencies at runtime:** zero analytics SDKs, zero remote fonts, zero cloud backends, and zero dynamic code loading.
- **Data at rest:** documents, notes, and Room database files live inside app-private internal storage. User-initiated backups are exported strictly through the Android Storage Access Framework to a location chosen by the user.

## WebView Hardening & External-Request Blocking

`LocalLatexWebView` enforces layered isolation for rendered HTML/LaTeX output:

- **Strict Content Security Policy (CSP):** injected into every HTML payload (`default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; img-src file: data:; font-src data: file:;`).
- **Network loads disabled:** `blockNetworkLoads = true`, `blockNetworkImage = true`, `cacheMode = WebSettings.LOAD_NO_CACHE`, and `mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW`.
- **Storage & cross-origin access disabled:** `domStorageEnabled = false`, `databaseEnabled = false`, `allowContentAccess = false`, `allowFileAccessFromFileURLs = false`, and `allowUniversalAccessFromFileURLs = false`.
- **Request interception:** `shouldInterceptRequest` blocks every scheme other than `data:`, `about:`, and canonical `file:` paths strictly inside the active document's `allowedAssetRoot` prefix, returning HTTP `403 Blocked Offline`.
- **Navigation interception:** `shouldOverrideUrlLoading` blocks external URL launches and allows only internal `folio://` fragment anchor jumps.
- **Safe disposal:** `removeJavascriptInterface("FolioBridge")`, `loadUrl("about:blank")`, history clearing, and `destroy()` execute on composable disposal.

## ZIP-Slip & Archive Safety

`ZipArchiveAdapter` guards both `.zip` LaTeX project imports and `schemaVersion: 2` vault backup restores:

- **Null-byte & empty-path rejection:** rejects archive entries containing `\u0000` or blank paths.
- **Absolute path & drive-prefix rejection:** rejects entries starting with `/` or Windows drive letters (e.g., `C:`).
- **Traversal rejection:** normalizes backslashes and rejects any path containing a `..` segment before file creation.
- **Canonical destination verification:** resolves `File(targetDir, safeRel).canonicalFile` and verifies its path strictly starts with `targetDir.canonicalPath + File.separator`.
- **Extension allowlist:** permits only `tex`, `ltx`, `txt`, `bib`, `sty`, `cls`, `png`, `jpg`, `jpeg`, `svg`, and `webp` files during LaTeX project import.
- **Resource exhaustion limits:** enforces bounded extraction limits (`16 MB` per entry, `64 MB` total, `500` entries max).
- **Schema validation:** rejects backups missing `schemaVersion` or specifying an unsupported/future version before modifying local storage or database tables.
- **Atomic cleanup on failure:** deletes the partial document directory if an archive import throws an exception.

## Supported Versions

| Version | Supported |
| ------- | --------- |
| 2.0.x   | Yes       |
| < 2.0   | No        |

## Reporting a Vulnerability

If you discover a security issue (such as a zip-slip bypass, CSP escape, or unintended local file exposure), please **do not** open a public issue with exploit details.

1. Use the repository's **Private Vulnerability Reporting** advisory tab if enabled, or contact the maintainer directly via the email address listed in repository metadata.
2. Include the affected Folio version, steps to reproduce (with a minimal synthetic `.tex` or `.zip` fixture if applicable), and expected vs. actual behavior.
3. Maintainers aim to acknowledge reports within **72 hours** and coordinate a patched release and advisory timeline once verified.
