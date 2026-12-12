# Nepal Browser Android build host

Use an isolated x86-64 Linux environment dedicated to this project. Do not attach a personal workstation with credentials to a public repository. Use a disposable runner with no access to production signing keys or private networks. No runner registration or package installation is performed by this check.

Run the following from the migration branch before attaching the host. Point the last command at the existing filesystem that will hold the Chromium source and build output.

```sh
cd browser-app/linux-builder
python3 test_preflight.py
python3 preflight.py /path/to/build/volume
```

The check reports host and toolchain prerequisites. Verify the actual runner quota, Android dependencies and available space separately. Leave substantial headroom beyond the minimum for a complete build. See the [development build guide](../brave-port/README.md) for the pinned sources and local build steps. The existing GitHub Actions workflow targets self-hosted, linux and x64. A previous job may start when a matching runner comes online. Review queued jobs first. An expired run must be rerun in Actions. The development APK stays separate from WebView releases.
