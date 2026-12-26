# Root My Pixel

**Root My Pixel** is an Android application designed to automate root access on **Google Pixel** devices leveraging the **NebuSec IonStack** exploit (CVE-2026-43499) and **CVE-2026-98260** standalone timer payloads adapted from **[alex193a/Pixel-Timer](https://github.com/alex193a/Pixel-Timer)**, and integrating **KernelSU Next**.

---

## CVE-2026-98260 standalone payloads (CP4A.261205 builds)

For builds where CVE-2026-43499 is already patched, Root My Pixel also ships standalone CVE-2026-98260 payloads. They are static executables derived from [alex193a/Pixel-Timer](https://github.com/alex193a/Pixel-Timer), executed by the native helper through `--run-standalone`; the root worker installs the embedded `su` daemon and the app then continues with the normal KernelSU Next late-load flow.

| Devices | Codename(s) | Build | Kernel | Payload asset | Status |
|---|---|---|---|---|---|
| Pixel 8 Pro | `husky` | `CP3A.261005.005` | `6.1.162-android14-11-g9dd05ae3a1de-ab16261587` | `exploits98260/libtimer_husky.so` | device-tested |
| Pixel 9a | `tegu` | `CP4A.261205.008.B2` | `6.1.172-android14-11-g685790ab5382-ab16614533` | `exploits98260/libtimer_pixel9.so` | device-tested |
| Pixel 9 / 9 Pro / 9 Pro XL / 9 Pro Fold | `tokay` / `caiman` / `komodo` / `comet` | `CP4A.261205.008.B2` | `6.1.172-android14-11-g685790ab5382-ab16614533` | `exploits98260/libtimer_pixel9.so` | device-tested |
| Pixel 10a | `stallion` | `CP4A.261205.008.B4` | `6.1.172-android14-11-g7275f8d02a81-ab16585500` | `exploits98260/libtimer_stallion.so` | kernel-image verified |
| Pixel 10 / 10 Pro / 10 Pro XL / 10 Pro Fold | `frankel` / `blazer` / `mustang` / `rango` | `CP4A.261205.008.B3` | `6.12.81-android16-6-ge0dafbce8d5c-ab16588451-4k` | `exploits98260/libtimer_pixel10.so` | device-tested (Pixel 10) |
| Pixel 11 / 11 Pro / 11 Pro XL / 11 Pro Fold | `cubs` / `grizzly` / `kodiak` / `yogi` | `CP4A.261205.008.A2` / `.B2` | `6.12.81-android16-6-gda51e9e59a3c-ab16583845-4k` | `exploits98260/libtimer_pixel11.so` | device-tested (Pixel 11 Pro XL) |

The Pixel 11 payload supports the order-0 `posix_timers_cache` slab layout used by that kernel, while the legacy CVE-2026-43499 payload path remains unchanged for all previously supported profiles. Profiles carry `cve` and `payloadKind` fields in `assets/profiles.json`.

---

## How the Application Works

Root My Pixel lets you *temporarily* gain root access with KernelSU Next in just one tap.

### Installation Workflow

1. **Device Detection & Profiling**
   - At startup, the app uses native JNI (`NativeProbe`), `/proc/version` queries, and system properties to detect the device codename, kernel version, CPU ABI, memory page size, and build display ID.
   - Via `ResolveTargetUseCase`, it matches the device details against supported target profiles defined in `assets/profiles.json`.

2. **Shizuku Integration**
   - The app uses **Shizuku** (UID 2000) to acquire ADB shell privileges without needing initial root access, which is required to stage and execute payload binaries in `/data/local/tmp`.
   - A managed `ExploitService` is bound via Binder IPC to stream exploit execution logs to the UI in real time.

3. **Exploit Payload Extraction & Execution**
   - Precompiled binary payloads (`.so` for CVE-2026-43499, standalone executables for CVE-2026-98260) corresponding to each supported build and the native helper tool (`libcve43499root.so`) are extracted from APK assets to `/data/local/tmp`.
   - The IonStack exploit (CVE-2026-43499) or a CVE-2026-98260 standalone timer payload is executed to establish a local root daemon socket (`temp_su.sock`), acquiring full `root` privileges.

4. **KernelSU Next Integration**
   - Staging of the `ksud` binary matching the device's Kernel Module Interface (KMI, e.g., `android15-6.6`).
   - The app triggers the KernelSU Next **late-load** mechanism (`ksud late-load --kmi <kmi> --package-name com.rifsxd.ksunext`).
   - Verifies KernelSU Next through its UAPI, with `ksud debug info` and `/proc/modules` as compatibility fallbacks.
   - Checks that the KernelSU Next Manager app (`com.rifsxd.ksunext`) is installed to manage root permissions.

5. **User Interface & Management Tools**
   - Real-time live log progress monitoring.
   - Handy actions for **Soft Reboot** (restarting `system_server`) and **Log Exporting** for debugging purposes.

---

## Supported Devices & Build Profiles

| Device                | Codename   | Supported Builds   | Kernel KMI      | Tested |
|:----------------------|:-----------|:------------------|:----------------|:--------|
| **Pixel 11**          | `cubs`     | 6 builds, `CD1A.260618.001.A7` → `CD1A.261005.003.B1` ([matrix](#pixel-11-cubs--build-matrix)) | `android16-6.12`| ✅      |
| **Pixel 11 Pro**      | `grizzly`  | 6 builds, `CD1A.260618.001.A7` → `CD1A.261005.003.B1` ([matrix](#pixel-11-pro-grizzly--build-matrix)) | `android16-6.12`| ✅      |
| **Pixel 11 Pro XL**   | `kodiak`   | 6 builds, `CD1A.260618.001.A7` → `CD1A.261005.003.B1` ([matrix](#pixel-11-pro-xl-kodiak--build-matrix)) | `android16-6.12`| ✅      |
| **Pixel 11 Pro Fold** | `yogi`     | 6 builds, `CD1A.260618.001.A9` → `CD1A.261005.003.B1` ([matrix](#pixel-11-pro-fold-yogi--build-matrix)) | `android16-6.12`| ✅      |
| **Pixel 10**          | `frankel`  | 35 builds, `BD1A.250702.001` → `CP2A.260805.005` ([matrix](#pixel-10-frankel--build-matrix)) | `android15-6.6` | ✅      |
| **Pixel 10 Pro**      | `blazer`   | 35 builds, `BD1A.250702.001` → `CP2A.260805.005` ([matrix](#pixel-10-pro-blazer--build-matrix)) | `android15-6.6` | ✅      |
| **Pixel 10 Pro XL**   | `mustang`  | 35 builds, `BD1A.250702.001` → `CP2A.260805.005` ([matrix](#pixel-10-pro-xl-mustang--build-matrix)) | `android15-6.6` | ✅      |
| **Pixel 10 Pro Fold** | `rango`    | 30 builds, `BD3A.250808.001` → `CP2A.260805.005` ([matrix](#pixel-10-pro-fold-rango--build-matrix)) | `android15-6.6` | ✅      |
| **Pixel 10a**         | `stallion` | 11 builds, `BD6A.251031.001.A4` → `CP2A.260805.005` ([matrix](#pixel-10a-stallion--build-matrix)) | `android14-6.1` | ✅      |
| **Pixel 9 Pro Fold**  | `comet`    | 51 builds, `AD1A.240530.030` → `CP2A.260805.005` ([matrix](#pixel-9-pro-fold-comet--build-matrix)) | `android14-6.1` | ✅      |
| **Pixel 9 Pro**       | `caiman`   | 52 builds, `AD1A.240530.030` → `CP2A.260805.005` ([matrix](#pixel-9-pro-caiman--build-matrix)) | `android14-6.1` | ✅      |
| **Pixel 9 Pro XL**    | `komodo`   | 52 builds, `AD1A.240530.030` → `CP2A.260805.005` ([matrix](#pixel-9-pro-xl-komodo--build-matrix)) | `android14-6.1` | ✅      |
| **Pixel 9**           | `tokay`    | 53 builds, `AD1A.240530.030` → `CP2A.260805.005` ([matrix](#pixel-9-tokay--build-matrix)) | `android14-6.1` | ✅      |
| **Pixel 9a**          | `tegu`     | 32 builds, `BD4A.240925.111` → `CP2A.260805.005` ([matrix](#pixel-9a-tegu--build-matrix)) | `android14-6.1` | ✅      |
| **Pixel 8 Pro**       | `husky`    | 21 builds on 6.1, `BP1A.250305.019` → `CP2A.260805.005` ([matrix](#pixel-8-pro-husky--build-matrix)) | `android14-6.1` | ✅      |
| **Pixel 8**           | `shiba`    | 21 builds on 6.1, `BP1A.250305.019` → `CP2A.260805.005` ([matrix](#pixel-8-shiba--build-matrix)) | `android14-6.1` | ✅      |
| **Pixel 8a**          | `akita`    | 21 builds on 6.1, `BP1A.250305.019` → `CP2A.260805.005` ([matrix](#pixel-8a-akita--build-matrix)) | `android14-6.1` | ✅      |
| **Pixel 7a**          | `lynx`     | 18 builds on 6.1, `BP1A.250305.019` → `CP2A.260805.005` ([matrix](#pixel-7a-lynx--build-matrix)) | `android14-6.1` | ✅      |
| **Pixel 7 Pro**       | `cheetah`  | 15 builds on 6.1, `BP1A.250305.019` → `CP2A.260805.005` ([matrix](#pixel-7-pro-cheetah--build-matrix)) | `android14-6.1` | ✅      |
| **Pixel 7**           | `panther`  | 15 builds on 6.1, `BP1A.250305.019` → `CP2A.260805.005` ([matrix](#pixel-7-panther--build-matrix)) | `android14-6.1` | ✅      |
| **Pixel 6a**          | `bluejay`  | 14 builds, all on 6.1, `BP2A.250705.008` → `CP2A.260805.005` ([matrix](#pixel-6a-bluejay--build-matrix)) | `android14-6.1` | ✅      |
| **Pixel 6**           | `oriole`   | 16 builds on 6.1, `BP1A.250305.019` → `CP3A.261005.002.A2` ([matrix](#pixel-6-oriole--build-matrix)) | `android14-6.1` | ✅      |
| **Pixel 6 Pro**       | `raven`    | 16 builds on 6.1, `BP1A.250305.019` → `CP3A.261005.002.A2` ([matrix](#pixel-6-pro-raven--build-matrix)) | `android14-6.1` | ✅      |
| **Pixel Fold**        | `felix`    | 19 builds on 6.1, `BP1A.250305.019` → `CP2A.260805.005` ([matrix](#pixel-fold-felix--build-matrix)) | `android14-6.1` | ✅      |
| **Pixel Tablet**      | `tangorpro`| 17 builds on 6.1, `BP1A.250305.020.T2` → `CP2A.260805.005` ([matrix](#pixel-tablet-tangorpro--build-matrix)) | `android14-6.1` | ✅      |

### Pixel 10 Pro XL (`mustang`) — build matrix

Every `mustang` build published on the Google OTA page was analysed from its own
`boot.img` (kernel identity, symbol offsets, struct layouts and the
`remove_waiter()` patch state for CVE-2026-43499). Builds that ship the same GKI
kernel Image share one payload target.

`✅ static` = payload target built and statically verified against the exact
kernel (symbols, struct layouts via DWARF, slide geometry); not yet validated on
a physical device. `🚫 PATCHED` = the kernel already contains the upstream fix
(`remove_waiter()` uses `waiter->task` instead of `current`); no payload is
shipped, because the GhostLock primitive is no longer reachable.

<details>
<summary>39 builds analysed — 35 supported, 4 patched</summary>

| Build | Kernel | Exploit payload |
|---|---|---|
| `BD1A.250702.001` | `6.6.82-android15-8` | ✅ static |
| `BD1A.250702.001.A3` | `6.6.82-android15-8` | ✅ static |
| `BD3A.250721.001` | `6.6.82-android15-8` | ✅ static |
| `BD3A.250721.001.A1` | `6.6.82-android15-8` | ✅ static |
| `BD3A.250721.001.B7` | `6.6.82-android15-8` | ✅ static |
| `BD3A.250721.001.E1` | `6.6.82-android15-8` | ✅ static |
| `BD3A.251005.003.J5` | `6.6.82-android15-8` | ✅ static |
| `BD3A.251005.003.W3` | `6.6.82-android15-8` | ✅ static |
| `BD3A.251005.003.J6` | `6.6.82-android15-8` | ✅ static |
| `BD3A.251005.003.W4` | `6.6.82-android15-8` | ✅ static |
| `BD3A.251105.010.E1` | `6.6.82-android15-8` | ✅ static |
| `BD3A.251105.010.F1` | `6.6.82-android15-8` | ✅ static |
| `BD3A.251105.010.J3` | `6.6.82-android15-8` | ✅ static |
| `BP4A.251205.006` | `6.6.98-android15-8` | ✅ static |
| `BP4A.251205.006.A1` | `6.6.98-android15-8` | ✅ static |
| `BP4A.251205.006.C1` | `6.6.98-android15-8` | ✅ static |
| `BP4A.251205.006.A4` | `6.6.98-android15-8` | ✅ static |
| `BP4A.251205.006.C2` | `6.6.98-android15-8` | ✅ static |
| `BP4A.251205.006.E1` | `6.6.98-android15-8` | ✅ static |
| `BP4A.260105.004.A2` | `6.6.98-android15-8` | ✅ static |
| `BP4A.260105.004.C2` | `6.6.98-android15-8` | ✅ static |
| `BP4A.260105.004.E1` | `6.6.98-android15-8` | ✅ static |
| `BP4A.260205.001` | `6.6.98-android15-8` | ✅ static |
| `BP4A.260205.001.A1` | `6.6.98-android15-8` | ✅ static |
| `BP4A.260205.001.C1` | `6.6.98-android15-8` | ✅ static |
| `CP1A.260305.018` | `6.6.102-android15-8` | ✅ static |
| `CP1A.260405.005` | `6.6.102-android15-8` | ✅ static |
| `CP1A.260505.005` | `6.6.102-android15-8` | ✅ static |
| `CP1A.260505.005.A1` | `6.6.102-android15-8` | ✅ static |
| `CP2A.260605.012` | `6.6.118-android15-8` | ✅ static |
| `CP2A.260605.012.C1` | `6.6.118-android15-8` | ✅ static |
| `CP2A.260705.006` | `6.6.118-android15-8` | ✅ device-tested |
| `CP2A.260705.006.A1` | `6.6.118-android15-8` | ✅ static |
| `CP2A.260805.005` | `6.6.118-android15-8` | ✅ static |
| `CP2A.260805.005.A1` | `6.6.118-android15-8` | ✅ static |
| `CP3A.260905.009` | `6.6.127-android15-8` | 🚫 PATCHED |
| `CP3A.261005.005` | `6.6.127-android15-8` | 🚫 PATCHED |
| `CP4A.261105.040.A1` | `6.12.81-android16-6` | 🚫 PATCHED |
| `CP4A.261205.008.B3` | `6.12.81-android16-6` | 🚫 PATCHED |

</details>

> The first patched Pixel 10 Pro XL build is `CP3A.260905.009` (kernel
> `6.6.127`). Android Common Kernel backported the fix before the upstream
> `6.6.140` tag, so a version-number check alone misreports these kernels as
> vulnerable.


### Pixel 10 (`frankel`) — build matrix

Same analysis and rules as the mustang matrix above: one payload target per
unique GKI kernel Image, `✅ static` until a physical-device run, `🚫 PATCHED`
from the first build whose kernel carries the CVE-2026-43499 fix.

<details>
<summary>39 builds analysed — 35 supported, 4 patched</summary>

| Build | Kernel | Exploit payload |
|---|---|---|
| `BD1A.250702.001` | `6.6.82-android15-8` | ✅ static |
| `BD1A.250702.001.A3` | `6.6.82-android15-8` | ✅ static |
| `BD3A.250721.001` | `6.6.82-android15-8` | ✅ static |
| `BD3A.250721.001.A1` | `6.6.82-android15-8` | ✅ static |
| `BD3A.250721.001.B7` | `6.6.82-android15-8` | ✅ static |
| `BD3A.250721.001.E1` | `6.6.82-android15-8` | ✅ static |
| `BD3A.251005.003.J5` | `6.6.82-android15-8` | ✅ static |
| `BD3A.251005.003.W3` | `6.6.82-android15-8` | ✅ static |
| `BD3A.251005.003.J6` | `6.6.82-android15-8` | ✅ static |
| `BD3A.251005.003.W4` | `6.6.82-android15-8` | ✅ static |
| `BD3A.251105.010.E1` | `6.6.82-android15-8` | ✅ static |
| `BD3A.251105.010.F1` | `6.6.82-android15-8` | ✅ static |
| `BD3A.251105.010.J3` | `6.6.82-android15-8` | ✅ static |
| `BP4A.251205.006` | `6.6.98-android15-8` | ✅ static |
| `BP4A.251205.006.A1` | `6.6.98-android15-8` | ✅ static |
| `BP4A.251205.006.C1` | `6.6.98-android15-8` | ✅ static |
| `BP4A.251205.006.A4` | `6.6.98-android15-8` | ✅ static |
| `BP4A.251205.006.C2` | `6.6.98-android15-8` | ✅ static |
| `BP4A.251205.006.E1` | `6.6.98-android15-8` | ✅ static |
| `BP4A.260105.004.A2` | `6.6.98-android15-8` | ✅ static |
| `BP4A.260105.004.C2` | `6.6.98-android15-8` | ✅ static |
| `BP4A.260105.004.E1` | `6.6.98-android15-8` | ✅ static |
| `BP4A.260205.001` | `6.6.98-android15-8` | ✅ static |
| `BP4A.260205.001.A1` | `6.6.98-android15-8` | ✅ static |
| `BP4A.260205.001.C1` | `6.6.98-android15-8` | ✅ static |
| `CP1A.260305.018` | `6.6.102-android15-8` | ✅ static |
| `CP1A.260405.005` | `6.6.102-android15-8` | ✅ static |
| `CP1A.260505.005` | `6.6.102-android15-8` | ✅ static |
| `CP1A.260505.005.A1` | `6.6.102-android15-8` | ✅ static |
| `CP2A.260605.012` | `6.6.118-android15-8` | ✅ static |
| `CP2A.260605.012.C1` | `6.6.118-android15-8` | ✅ static |
| `CP2A.260705.006` | `6.6.118-android15-8` | ✅ device-tested |
| `CP2A.260705.006.A1` | `6.6.118-android15-8` | ✅ static |
| `CP2A.260805.005` | `6.6.118-android15-8` | ✅ static |
| `CP2A.260805.005.A1` | `6.6.118-android15-8` | ✅ static |
| `CP3A.260905.009` | `6.6.127-android15-8` | 🚫 PATCHED |
| `CP3A.261005.005` | `6.6.127-android15-8` | 🚫 PATCHED |
| `CP4A.261105.040.A1` | `6.12.81-android16-6` | 🚫 PATCHED |
| `CP4A.261205.008.B3` | `6.12.81-android16-6` | 🚫 PATCHED |

</details>



### Pixel 10 Pro (`blazer`) — build matrix

Same analysis and rules as the mustang matrix above.

<details>
<summary>39 builds analysed — 35 supported, 4 patched</summary>

| Build | Kernel | Exploit payload |
|---|---|---|
| `BD1A.250702.001` | `6.6.82-android15-8` | ✅ static |
| `BD1A.250702.001.A3` | `6.6.82-android15-8` | ✅ static |
| `BD3A.250721.001` | `6.6.82-android15-8` | ✅ static |
| `BD3A.250721.001.A1` | `6.6.82-android15-8` | ✅ static |
| `BD3A.250721.001.B7` | `6.6.82-android15-8` | ✅ static |
| `BD3A.250721.001.E1` | `6.6.82-android15-8` | ✅ static |
| `BD3A.251005.003.J5` | `6.6.82-android15-8` | ✅ static |
| `BD3A.251005.003.W3` | `6.6.82-android15-8` | ✅ static |
| `BD3A.251005.003.J6` | `6.6.82-android15-8` | ✅ static |
| `BD3A.251005.003.W4` | `6.6.82-android15-8` | ✅ static |
| `BD3A.251105.010.E1` | `6.6.82-android15-8` | ✅ static |
| `BD3A.251105.010.F1` | `6.6.82-android15-8` | ✅ static |
| `BD3A.251105.010.J3` | `6.6.82-android15-8` | ✅ static |
| `BP4A.251205.006` | `6.6.98-android15-8` | ✅ static |
| `BP4A.251205.006.A1` | `6.6.98-android15-8` | ✅ static |
| `BP4A.251205.006.C1` | `6.6.98-android15-8` | ✅ static |
| `BP4A.251205.006.A4` | `6.6.98-android15-8` | ✅ static |
| `BP4A.251205.006.C2` | `6.6.98-android15-8` | ✅ static |
| `BP4A.251205.006.E1` | `6.6.98-android15-8` | ✅ static |
| `BP4A.260105.004.A2` | `6.6.98-android15-8` | ✅ static |
| `BP4A.260105.004.C2` | `6.6.98-android15-8` | ✅ static |
| `BP4A.260105.004.E1` | `6.6.98-android15-8` | ✅ static |
| `BP4A.260205.001` | `6.6.98-android15-8` | ✅ static |
| `BP4A.260205.001.A1` | `6.6.98-android15-8` | ✅ static |
| `BP4A.260205.001.C1` | `6.6.98-android15-8` | ✅ static |
| `CP1A.260305.018` | `6.6.102-android15-8` | ✅ static |
| `CP1A.260405.005` | `6.6.102-android15-8` | ✅ static |
| `CP1A.260505.005` | `6.6.102-android15-8` | ✅ static |
| `CP1A.260505.005.A1` | `6.6.102-android15-8` | ✅ static |
| `CP2A.260605.012` | `6.6.118-android15-8` | ✅ static |
| `CP2A.260605.012.C1` | `6.6.118-android15-8` | ✅ static |
| `CP2A.260705.006` | `6.6.118-android15-8` | ✅ device-tested |
| `CP2A.260705.006.A1` | `6.6.118-android15-8` | ✅ static |
| `CP2A.260805.005` | `6.6.118-android15-8` | ✅ static |
| `CP2A.260805.005.A1` | `6.6.118-android15-8` | ✅ static |
| `CP3A.260905.009` | `6.6.127-android15-8` | 🚫 PATCHED |
| `CP3A.261005.005` | `6.6.127-android15-8` | 🚫 PATCHED |
| `CP4A.261105.040.A1` | `6.12.81-android16-6` | 🚫 PATCHED |
| `CP4A.261205.008.B3` | `6.12.81-android16-6` | 🚫 PATCHED |

</details>


### Pixel 10 Pro Fold (`rango`) — build matrix

Same analysis and rules as the mustang matrix above.

<details>
<summary>34 builds analysed — 30 supported, 4 patched</summary>

| Build | Kernel | Exploit payload |
|---|---|---|
| `BD3A.250808.001` | `6.6.82-android15-8` | ✅ static |
| `BD3A.251005.003` | `6.6.82-android15-8` | ✅ static |
| `BD3A.251005.003.J2` | `6.6.82-android15-8` | ✅ static |
| `BD3A.251005.003.E1` | `6.6.82-android15-8` | ✅ static |
| `BD3A.251005.003.F1` | `6.6.82-android15-8` | ✅ static |
| `BD3A.251105.010.E1` | `6.6.82-android15-8` | ✅ static |
| `BD3A.251105.010.F1` | `6.6.82-android15-8` | ✅ static |
| `BD3A.251105.010.J3` | `6.6.82-android15-8` | ✅ static |
| `BP4A.251205.006` | `6.6.98-android15-8` | ✅ static |
| `BP4A.251205.006.A1` | `6.6.98-android15-8` | ✅ static |
| `BP4A.251205.006.C1` | `6.6.98-android15-8` | ✅ static |
| `BP4A.251205.006.A4` | `6.6.98-android15-8` | ✅ static |
| `BP4A.251205.006.C2` | `6.6.98-android15-8` | ✅ static |
| `BP4A.251205.006.E1` | `6.6.98-android15-8` | ✅ static |
| `BP4A.260105.004.A2` | `6.6.98-android15-8` | ✅ static |
| `BP4A.260105.004.C2` | `6.6.98-android15-8` | ✅ static |
| `BP4A.260105.004.E1` | `6.6.98-android15-8` | ✅ static |
| `BP4A.260205.001` | `6.6.98-android15-8` | ✅ static |
| `BP4A.260205.001.A1` | `6.6.98-android15-8` | ✅ static |
| `BP4A.260205.001.C1` | `6.6.98-android15-8` | ✅ static |
| `CP1A.260305.018` | `6.6.102-android15-8` | ✅ static |
| `CP1A.260405.005` | `6.6.102-android15-8` | ✅ static |
| `CP1A.260505.005` | `6.6.102-android15-8` | ✅ static |
| `CP1A.260505.005.A1` | `6.6.102-android15-8` | ✅ static |
| `CP2A.260605.012` | `6.6.118-android15-8` | ✅ static |
| `CP2A.260605.012.C1` | `6.6.118-android15-8` | ✅ static |
| `CP2A.260705.006` | `6.6.118-android15-8` | ✅ device-tested |
| `CP2A.260705.006.A1` | `6.6.118-android15-8` | ✅ static |
| `CP2A.260805.005` | `6.6.118-android15-8` | ✅ static |
| `CP2A.260805.005.A1` | `6.6.118-android15-8` | ✅ static |
| `CP3A.260905.009` | `6.6.127-android15-8` | 🚫 PATCHED |
| `CP3A.261005.005` | `6.6.127-android15-8` | 🚫 PATCHED |
| `CP4A.261105.040.A1` | `6.12.81-android16-6` | 🚫 PATCHED |
| `CP4A.261205.008.B3` | `6.12.81-android16-6` | 🚫 PATCHED |

</details>


### Pixel 10a (`stallion`) — build matrix

stallion is on the `android14-6.1` KMI, so these payloads use the 6.1 source set
(`src/61/`, TCP/pselect route) rather than the 6.6 one. Same analysis and rules
as the mustang matrix above.

<details>
<summary>15 builds analysed — 11 supported, 4 patched</summary>

| Build | Kernel | Exploit payload |
|---|---|---|
| `BD6A.251031.001.A4` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260305.018` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260405.005` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260505.005` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260505.005.A1` | `6.1.145-android14-11` | ✅ static |
| `CP2A.260605.012` | `6.1.157-android14-11` | ✅ static |
| `CP2A.260605.012.C1` | `6.1.157-android14-11` | ✅ static |
| `CP2A.260705.006` | `6.1.157-android14-11` | ✅ static |
| `CP2A.260705.006.A1` | `6.1.157-android14-11` | ✅ static |
| `CP2A.260805.005` | `6.1.157-android14-11` | ✅ device-tested |
| `CP2A.260805.005.A1` | `6.1.157-android14-11` | ✅ static |
| `CP3A.260905.009` | `6.1.162-android14-11` | 🚫 PATCHED |
| `CP3A.261005.005` | `6.1.162-android14-11` | 🚫 PATCHED |
| `CP4A.261105.040.A1` | `6.1.172-android14-11` | 🚫 PATCHED |
| `CP4A.261205.008.B4` | `6.1.172-android14-11` | 🚫 PATCHED |

</details>


### Pixel 11 (`cubs`) — build matrix

Same analysis and rules as the mustang matrix above, on the `android16-6.12`
KMI. Struct layouts for the new kernels were verified from the BTF embedded in
the Image (no CI vmlinux is published for those builds).

<details>
<summary>10 builds analysed — 6 supported, 4 patched</summary>

| Build | Kernel | Exploit payload |
|---|---|---|
| `CD1A.260618.001.A7` | `6.12.69-android16-6` | ✅ static |
| `CD1A.260618.001.C2` | `6.12.69-android16-6` | ✅ device-tested |
| `CD1A.260714.001.A9` | `6.12.69-android16-6` | ✅ static |
| `CD1A.260905.001.B1` | `6.12.69-android16-6` | ✅ static |
| `CD1A.261005.003` | `6.12.69-android16-6` | ✅ static |
| `CD1A.261005.003.B1` | `6.12.69-android16-6` | ✅ static |
| `CP4A.261105.040.B2` | `6.12.81-android16-6` | 🚫 PATCHED |
| `CP4A.261105.040.D1` | `6.12.81-android16-6` | 🚫 PATCHED |
| `CP4A.261205.008.A2` | `6.12.81-android16-6` | 🚫 PATCHED |
| `CP4A.261205.008.B2` | `6.12.81-android16-6` | 🚫 PATCHED |

</details>


### Pixel 11 Pro (`grizzly`) — build matrix

Same analysis and rules as the mustang matrix above, on the `android16-6.12`
KMI (struct layouts verified from the Image BTF).

<details>
<summary>10 builds analysed — 6 supported, 4 patched</summary>

| Build | Kernel | Exploit payload |
|---|---|---|
| `CD1A.260618.001.A7` | `6.12.69-android16-6` | ✅ static |
| `CD1A.260618.001.C2` | `6.12.69-android16-6` | ✅ device-tested |
| `CD1A.260714.001.A9` | `6.12.69-android16-6` | ✅ static |
| `CD1A.260905.001.B1` | `6.12.69-android16-6` | ✅ static |
| `CD1A.261005.003` | `6.12.69-android16-6` | ✅ static |
| `CD1A.261005.003.B1` | `6.12.69-android16-6` | ✅ static |
| `CP4A.261105.040.B2` | `6.12.81-android16-6` | 🚫 PATCHED |
| `CP4A.261105.040.D1` | `6.12.81-android16-6` | 🚫 PATCHED |
| `CP4A.261205.008.A2` | `6.12.81-android16-6` | 🚫 PATCHED |
| `CP4A.261205.008.B2` | `6.12.81-android16-6` | 🚫 PATCHED |

</details>


### Pixel 11 Pro XL (`kodiak`) — build matrix

Same analysis and rules as the mustang matrix above, on the `android16-6.12`
KMI (struct layouts verified from the Image BTF).

<details>
<summary>10 builds analysed — 6 supported, 4 patched</summary>

| Build | Kernel | Exploit payload |
|---|---|---|
| `CD1A.260618.001.A7` | `6.12.69-android16-6` | ✅ static |
| `CD1A.260618.001.C2` | `6.12.69-android16-6` | ✅ device-tested |
| `CD1A.260714.001.A9` | `6.12.69-android16-6` | ✅ static |
| `CD1A.260905.001.B1` | `6.12.69-android16-6` | ✅ static |
| `CD1A.261005.003` | `6.12.69-android16-6` | ✅ static |
| `CD1A.261005.003.B1` | `6.12.69-android16-6` | ✅ static |
| `CP4A.261105.040.B2` | `6.12.81-android16-6` | 🚫 PATCHED |
| `CP4A.261105.040.D1` | `6.12.81-android16-6` | 🚫 PATCHED |
| `CP4A.261205.008.A2` | `6.12.81-android16-6` | 🚫 PATCHED |
| `CP4A.261205.008.B2` | `6.12.81-android16-6` | 🚫 PATCHED |

</details>


### Pixel 11 Pro Fold (`yogi`) — build matrix

Same analysis and rules as the mustang matrix above, on the `android16-6.12`
KMI (struct layouts verified from the Image BTF).

<details>
<summary>10 builds analysed — 6 supported, 4 patched</summary>

| Build | Kernel | Exploit payload |
|---|---|---|
| `CD1A.260618.001.A9` | `6.12.69-android16-6` | ✅ static |
| `CD1A.260618.001.C3` | `6.12.69-android16-6` | ✅ device-tested |
| `CD1A.260714.001.A9` | `6.12.69-android16-6` | ✅ static |
| `CD1A.260905.001.B1` | `6.12.69-android16-6` | ✅ static |
| `CD1A.261005.003` | `6.12.69-android16-6` | ✅ static |
| `CD1A.261005.003.B1` | `6.12.69-android16-6` | ✅ static |
| `CP4A.261105.040.B2` | `6.12.81-android16-6` | 🚫 PATCHED |
| `CP4A.261105.040.D1` | `6.12.81-android16-6` | 🚫 PATCHED |
| `CP4A.261205.008.A2` | `6.12.81-android16-6` | 🚫 PATCHED |
| `CP4A.261205.008.B2` | `6.12.81-android16-6` | 🚫 PATCHED |

</details>


### Pixel 9 Pro XL (`komodo`) — build matrix

Same analysis and rules as the mustang matrix above, on the `android14-6.1` KMI. Every kernel in the series shares identical struct layouts (BTF check) and slide geometry (the 6.1.75 kernels differ only in `rt_mutex_adjust_prio_chain` internals).



<details>
<summary>56 builds analysed — 52 supported, 4 patched</summary>

| Build | Kernel | Exploit payload |
|---|---|---|
| `AD1A.240530.030` | `6.1.75-android14-11` | ✅ static |
| `AD1A.240530.030.A1` | `6.1.75-android14-11` | ✅ static |
| `AD1A.240530.030.A2` | `6.1.75-android14-11` | ✅ static |
| `AD1A.240530.047` | `6.1.75-android14-11` | ✅ static |
| `AD1A.240905.004` | `6.1.75-android14-11` | ✅ static |
| `AP3A.241005.015` | `6.1.75-android14-11` | ✅ static |
| `AP3A.241005.015.A2` | `6.1.75-android14-11` | ✅ static |
| `AP3A.241105.008` | `6.1.75-android14-11` | ✅ static |
| `AP4A.241205.013` | `6.1.84-android14-11` | ✅ static |
| `AP4A.241205.013.B1` | `6.1.84-android14-11` | ✅ static |
| `AP4A.241205.013.C1` | `6.1.84-android14-11` | ✅ static |
| `AP4A.250105.002` | `6.1.84-android14-11` | ✅ static |
| `AP4A.250105.002.B1` | `6.1.84-android14-11` | ✅ static |
| `AP4A.250105.002.C1` | `6.1.84-android14-11` | ✅ static |
| `AP4A.250205.002` | `6.1.84-android14-11` | ✅ static |
| `AP4A.250205.002.B2` | `6.1.84-android14-11` | ✅ static |
| `AP4A.250205.002.C1` | `6.1.84-android14-11` | ✅ static |
| `BP1A.250305.020` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250305.020.A2` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250405.007` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250405.007.A1` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250405.007.C1` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250405.007.D1` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250505.005` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250505.005.A1` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250505.005.C1` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250505.005.D1` | `6.1.99-android14-11` | ✅ static |
| `BP2A.250605.031.A2` | `6.1.124-android14-11` | ✅ static |
| `BP2A.250705.008` | `6.1.124-android14-11` | ✅ static |
| `BP2A.250805.005` | `6.1.124-android14-11` | ✅ static |
| `BP3A.250905.014` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251005.004.B1` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251005.004.B3` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251105.015` | `6.1.134-android14-11` | ✅ static |
| `BP4A.251205.006` | `6.1.145-android14-11` | ✅ static |
| `BP4A.251205.006.A1` | `6.1.145-android14-11` | ✅ static |
| `BP4A.251205.006.A4` | `6.1.145-android14-11` | ✅ static |
| `BP4A.251205.006.E1` | `6.1.145-android14-11` | ✅ static |
| `BP4A.260105.004.A2` | `6.1.145-android14-11` | ✅ static |
| `BP4A.260105.004.E1` | `6.1.145-android14-11` | ✅ static |
| `BP4A.260205.002` | `6.1.145-android14-11` | ✅ static |
| `BP4A.260205.002.A1` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260305.018` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260405.005` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260505.005` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260505.005.A1` | `6.1.145-android14-11` | ✅ static |
| `CP2A.260605.012` | `6.1.157-android14-11` | ✅ static |
| `CP2A.260605.012.C1` | `6.1.157-android14-11` | ✅ static |
| `CP2A.260705.006` | `6.1.157-android14-11` | ✅ device-tested |
| `CP2A.260705.006.A1` | `6.1.157-android14-11` | ✅ static |
| `CP2A.260805.005` | `6.1.157-android14-11` | ✅ static |
| `CP2A.260805.005.A1` | `6.1.157-android14-11` | ✅ static |
| `CP3A.260905.009` | `6.1.162-android14-11` | 🚫 PATCHED |
| `CP3A.261005.005` | `6.1.162-android14-11` | 🚫 PATCHED |
| `CP4A.261105.040.A1` | `6.1.172-android14-11` | 🚫 PATCHED |
| `CP4A.261205.008.B2` | `6.1.172-android14-11` | 🚫 PATCHED |

</details>


### Pixel 9 (`tokay`) — build matrix

Same analysis and rules as the mustang matrix above, on the `android14-6.1` KMI. `tokay-AD1A.240905.004` covers the whole 6.1.75 kernel group; all 14 kernels of the series share identical struct layouts (BTF) and slide geometry.



<details>
<summary>57 builds analysed — 53 supported, 4 patched</summary>

| Build | Kernel | Exploit payload |
|---|---|---|
| `AD1A.240530.030` | `6.1.75-android14-11` | ✅ static |
| `AD1A.240530.030.A1` | `6.1.75-android14-11` | ✅ static |
| `AD1A.240530.030.A2` | `6.1.75-android14-11` | ✅ static |
| `AD1A.240530.030.B1` | `6.1.75-android14-11` | ✅ static |
| `AD1A.240530.047` | `6.1.75-android14-11` | ✅ static |
| `AD1A.240905.004` | `6.1.75-android14-11` | ✅ device-tested |
| `AP3A.241005.015` | `6.1.75-android14-11` | ✅ static |
| `AP3A.241005.015.A2` | `6.1.75-android14-11` | ✅ static |
| `AP3A.241105.008` | `6.1.75-android14-11` | ✅ static |
| `AP4A.241205.013` | `6.1.84-android14-11` | ✅ static |
| `AP4A.241205.013.B1` | `6.1.84-android14-11` | ✅ static |
| `AP4A.241205.013.C1` | `6.1.84-android14-11` | ✅ static |
| `AP4A.250105.002` | `6.1.84-android14-11` | ✅ static |
| `AP4A.250105.002.B1` | `6.1.84-android14-11` | ✅ static |
| `AP4A.250105.002.C1` | `6.1.84-android14-11` | ✅ static |
| `AP4A.250205.002` | `6.1.84-android14-11` | ✅ static |
| `AP4A.250205.002.B2` | `6.1.84-android14-11` | ✅ static |
| `AP4A.250205.002.C1` | `6.1.84-android14-11` | ✅ static |
| `BP1A.250305.020` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250305.020.A2` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250405.007` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250405.007.A1` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250405.007.C1` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250405.007.D1` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250505.005` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250505.005.A1` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250505.005.C1` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250505.005.D1` | `6.1.99-android14-11` | ✅ static |
| `BP2A.250605.031.A2` | `6.1.124-android14-11` | ✅ static |
| `BP2A.250705.008` | `6.1.124-android14-11` | ✅ static |
| `BP2A.250805.005` | `6.1.124-android14-11` | ✅ static |
| `BP3A.250905.014` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251005.004.B1` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251005.004.B3` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251105.015` | `6.1.134-android14-11` | ✅ static |
| `BP4A.251205.006` | `6.1.145-android14-11` | ✅ static |
| `BP4A.251205.006.A1` | `6.1.145-android14-11` | ✅ static |
| `BP4A.251205.006.A4` | `6.1.145-android14-11` | ✅ static |
| `BP4A.251205.006.E1` | `6.1.145-android14-11` | ✅ static |
| `BP4A.260105.004.A2` | `6.1.145-android14-11` | ✅ static |
| `BP4A.260105.004.E1` | `6.1.145-android14-11` | ✅ static |
| `BP4A.260205.002` | `6.1.145-android14-11` | ✅ static |
| `BP4A.260205.002.A1` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260305.018` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260405.005` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260505.005` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260505.005.A1` | `6.1.145-android14-11` | ✅ static |
| `CP2A.260605.012` | `6.1.157-android14-11` | ✅ static |
| `CP2A.260605.012.C1` | `6.1.157-android14-11` | ✅ static |
| `CP2A.260705.006` | `6.1.157-android14-11` | ✅ device-tested |
| `CP2A.260705.006.A1` | `6.1.157-android14-11` | ✅ static |
| `CP2A.260805.005` | `6.1.157-android14-11` | ✅ static |
| `CP2A.260805.005.A1` | `6.1.157-android14-11` | ✅ static |
| `CP3A.260905.009` | `6.1.162-android14-11` | 🚫 PATCHED |
| `CP3A.261005.005` | `6.1.162-android14-11` | 🚫 PATCHED |
| `CP4A.261105.040.A1` | `6.1.172-android14-11` | 🚫 PATCHED |
| `CP4A.261205.008.B2` | `6.1.172-android14-11` | 🚫 PATCHED |

</details>


### Pixel 9 Pro (`caiman`) — build matrix

Same analysis and rules as the mustang matrix above, on the `android14-6.1` KMI. All 14 kernels of the series share identical struct layouts (BTF) and slide geometry.



<details>
<summary>56 builds analysed — 52 supported, 4 patched</summary>

| Build | Kernel | Exploit payload |
|---|---|---|
| `AD1A.240530.030` | `6.1.75-android14-11` | ✅ static |
| `AD1A.240530.030.A1` | `6.1.75-android14-11` | ✅ static |
| `AD1A.240530.030.A2` | `6.1.75-android14-11` | ✅ static |
| `AD1A.240530.047` | `6.1.75-android14-11` | ✅ static |
| `AD1A.240905.004` | `6.1.75-android14-11` | ✅ static |
| `AP3A.241005.015` | `6.1.75-android14-11` | ✅ static |
| `AP3A.241005.015.A2` | `6.1.75-android14-11` | ✅ static |
| `AP3A.241105.008` | `6.1.75-android14-11` | ✅ static |
| `AP4A.241205.013` | `6.1.84-android14-11` | ✅ static |
| `AP4A.241205.013.B1` | `6.1.84-android14-11` | ✅ static |
| `AP4A.241205.013.C1` | `6.1.84-android14-11` | ✅ static |
| `AP4A.250105.002` | `6.1.84-android14-11` | ✅ static |
| `AP4A.250105.002.B1` | `6.1.84-android14-11` | ✅ static |
| `AP4A.250105.002.C1` | `6.1.84-android14-11` | ✅ static |
| `AP4A.250205.002` | `6.1.84-android14-11` | ✅ static |
| `AP4A.250205.002.B2` | `6.1.84-android14-11` | ✅ static |
| `AP4A.250205.002.C1` | `6.1.84-android14-11` | ✅ static |
| `BP1A.250305.020` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250305.020.A2` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250405.007` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250405.007.A1` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250405.007.C1` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250405.007.D1` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250505.005` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250505.005.A1` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250505.005.C1` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250505.005.D1` | `6.1.99-android14-11` | ✅ static |
| `BP2A.250605.031.A2` | `6.1.124-android14-11` | ✅ static |
| `BP2A.250705.008` | `` | ✅ static |
| `BP2A.250705.008` | `6.1.124-android14-11` | ✅ static |
| `BP2A.250805.005` | `6.1.124-android14-11` | ✅ static |
| `BP3A.250905.014` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251005.004.B1` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251005.004.B3` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251105.015` | `6.1.134-android14-11` | ✅ static |
| `BP4A.251205.006` | `6.1.145-android14-11` | ✅ static |
| `BP4A.251205.006.A1` | `6.1.145-android14-11` | ✅ static |
| `BP4A.251205.006.A4` | `6.1.145-android14-11` | ✅ static |
| `BP4A.251205.006.E1` | `6.1.145-android14-11` | ✅ static |
| `BP4A.260105.004.A2` | `6.1.145-android14-11` | ✅ static |
| `BP4A.260105.004.E1` | `6.1.145-android14-11` | ✅ static |
| `BP4A.260205.002` | `6.1.145-android14-11` | ✅ static |
| `BP4A.260205.002.A1` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260305.018` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260405.005` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260505.005` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260505.005.A1` | `6.1.145-android14-11` | ✅ static |
| `CP2A.260605.012` | `6.1.157-android14-11` | ✅ static |
| `CP2A.260605.012.C1` | `6.1.157-android14-11` | ✅ static |
| `CP2A.260705.006` | `6.1.157-android14-11` | ✅ device-tested |
| `CP2A.260705.006.A1` | `6.1.157-android14-11` | ✅ static |
| `CP2A.260805.005` | `6.1.157-android14-11` | ✅ static |
| `CP2A.260805.005.A1` | `6.1.157-android14-11` | ✅ static |
| `CP3A.260905.009` | `6.1.162-android14-11` | 🚫 PATCHED |
| `CP3A.261005.005` | `6.1.162-android14-11` | 🚫 PATCHED |
| `CP4A.261105.040.A1` | `6.1.172-android14-11` | 🚫 PATCHED |
| `CP4A.261205.008.B2` | `6.1.172-android14-11` | 🚫 PATCHED |

</details>


### Pixel 9 Pro Fold (`comet`) — build matrix

Same analysis and rules as the mustang matrix above, on the `android14-6.1` KMI. All 14 kernels of the series share identical struct layouts (BTF) and slide geometry.



<details>
<summary>55 builds analysed — 51 supported, 4 patched</summary>

| Build | Kernel | Exploit payload |
|---|---|---|
| `AD1A.240530.030` | `6.1.75-android14-11` | ✅ static |
| `AD1A.240530.030.A1` | `6.1.75-android14-11` | ✅ static |
| `AD1A.240530.047` | `6.1.75-android14-11` | ✅ static |
| `AD1A.240905.004` | `6.1.75-android14-11` | ✅ static |
| `AP3A.241005.015` | `6.1.75-android14-11` | ✅ static |
| `AP3A.241005.015.A2` | `6.1.75-android14-11` | ✅ static |
| `AP3A.241105.008` | `6.1.75-android14-11` | ✅ static |
| `AP4A.241205.013` | `6.1.84-android14-11` | ✅ static |
| `AP4A.241205.013.B1` | `6.1.84-android14-11` | ✅ static |
| `AP4A.241205.013.C1` | `6.1.84-android14-11` | ✅ static |
| `AP4A.250105.002` | `6.1.84-android14-11` | ✅ static |
| `AP4A.250105.002.B1` | `6.1.84-android14-11` | ✅ static |
| `AP4A.250105.002.C1` | `6.1.84-android14-11` | ✅ static |
| `AP4A.250205.002` | `6.1.84-android14-11` | ✅ static |
| `AP4A.250205.002.B2` | `6.1.84-android14-11` | ✅ static |
| `AP4A.250205.002.C1` | `6.1.84-android14-11` | ✅ static |
| `BP1A.250305.020` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250305.020.A2` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250405.007` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250405.007.A1` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250405.007.C1` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250405.007.D1` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250505.005` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250505.005.A1` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250505.005.C1` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250505.005.D1` | `6.1.99-android14-11` | ✅ static |
| `BP2A.250605.031.A3` | `6.1.124-android14-11` | ✅ static |
| `BP2A.250705.008` | `6.1.124-android14-11` | ✅ static |
| `BP2A.250805.005` | `6.1.124-android14-11` | ✅ static |
| `BP3A.250905.014` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251005.004.B1` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251005.004.B3` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251105.015` | `6.1.134-android14-11` | ✅ static |
| `BP4A.251205.006` | `6.1.145-android14-11` | ✅ static |
| `BP4A.251205.006.A1` | `6.1.145-android14-11` | ✅ static |
| `BP4A.251205.006.A4` | `6.1.145-android14-11` | ✅ static |
| `BP4A.251205.006.E1` | `6.1.145-android14-11` | ✅ static |
| `BP4A.260105.004.A2` | `6.1.145-android14-11` | ✅ static |
| `BP4A.260105.004.E1` | `6.1.145-android14-11` | ✅ static |
| `BP4A.260205.002` | `6.1.145-android14-11` | ✅ static |
| `BP4A.260205.002.A1` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260305.018` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260405.005` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260505.005` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260505.005.A1` | `6.1.145-android14-11` | ✅ static |
| `CP2A.260605.012` | `6.1.157-android14-11` | ✅ static |
| `CP2A.260605.012.C1` | `6.1.157-android14-11` | ✅ static |
| `CP2A.260705.006` | `6.1.157-android14-11` | ✅ device-tested |
| `CP2A.260705.006.A1` | `6.1.157-android14-11` | ✅ static |
| `CP2A.260805.005` | `6.1.157-android14-11` | ✅ static |
| `CP2A.260805.005.A1` | `6.1.157-android14-11` | ✅ static |
| `CP3A.260905.009` | `6.1.162-android14-11` | 🚫 PATCHED |
| `CP3A.261005.005` | `6.1.162-android14-11` | 🚫 PATCHED |
| `CP4A.261105.040.A1` | `6.1.172-android14-11` | 🚫 PATCHED |
| `CP4A.261205.008.B2` | `6.1.172-android14-11` | 🚫 PATCHED |

</details>


### Pixel 9a (`tegu`) — build matrix

Same analysis and rules as the mustang matrix above, on the `android14-6.1` KMI. tegu also shipped the 6.1.99 image `ab12440485` that the other Pixel 9 devices never had.



<details>
<summary>36 builds analysed — 32 supported, 4 patched</summary>

| Build | Kernel | Exploit payload |
|---|---|---|
| `BD4A.240925.111` | `6.1.99-android14-11` | ✅ static |
| `BD4A.250405.003` | `6.1.99-android14-11` | ✅ static |
| `BD4A.250505.003` | `6.1.99-android14-11` | ✅ static |
| `BP2A.250605.031.A2` | `6.1.124-android14-11` | ✅ static |
| `BP2A.250705.008` | `6.1.124-android14-11` | ✅ static |
| `BP2A.250805.005` | `6.1.124-android14-11` | ✅ static |
| `BP3A.250905.014` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251005.004.A2` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251005.004.B1` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251005.004.A3` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251005.004.B2` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251105.015` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251105.015.J1` | `6.1.134-android14-11` | ✅ static |
| `BP4A.251205.006` | `6.1.145-android14-11` | ✅ static |
| `BP4A.251205.006.B1` | `6.1.145-android14-11` | ✅ static |
| `BP4A.251205.006.C1` | `6.1.145-android14-11` | ✅ static |
| `BP4A.251205.006.B3` | `6.1.145-android14-11` | ✅ static |
| `BP4A.251205.006.C2` | `6.1.145-android14-11` | ✅ static |
| `BP4A.251205.006.E1` | `6.1.145-android14-11` | ✅ static |
| `BP4A.260105.004.B2` | `6.1.145-android14-11` | ✅ static |
| `BP4A.260105.004.C2` | `6.1.145-android14-11` | ✅ static |
| `BP4A.260105.004.E1` | `6.1.145-android14-11` | ✅ static |
| `BP4A.260205.001` | `6.1.145-android14-11` | ✅ static |
| `BP4A.260205.001.B1` | `6.1.145-android14-11` | ✅ static |
| `BP4A.260205.001.C1` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260305.018` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260405.005` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260505.005` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260505.005.A1` | `6.1.145-android14-11` | ✅ static |
| `CP2A.260605.012` | `6.1.157-android14-11` | ✅ static |
| `CP2A.260705.006` | `6.1.157-android14-11` | ✅ device-tested |
| `CP2A.260805.005` | `6.1.157-android14-11` | ✅ static |
| `CP3A.260905.009` | `6.1.162-android14-11` | 🚫 PATCHED |
| `CP3A.261005.005` | `6.1.162-android14-11` | 🚫 PATCHED |
| `CP4A.261105.040.A1` | `6.1.172-android14-11` | 🚫 PATCHED |
| `CP4A.261205.008.B2` | `6.1.172-android14-11` | 🚫 PATCHED |

</details>


### Pixel 8a (`akita`) — build matrix

The seven 6.1 kernel Images are the same as the Pixel 9 series, already verified (BTF struct layouts, slide geometry). Early builds use kernel 5.15, which is not supported yet (separate implementation).



<details>
<summary>53 builds analysed — 21 supported on kernel 6.1, 4 patched, 28 deferred (kernel 5.15)</summary>

| Build | Kernel | Exploit payload |
|---|---|---|
| `UD2A.231203.054` | `5.15.131-android14-11` | ⏳ kernel not supported yet |
| `UD2A.231203.057` | `5.15.131-android14-11` | ⏳ kernel not supported yet |
| `UD2A.231203.057.A1` | `5.15.131-android14-11` | ⏳ kernel not supported yet |
| `UD2A.240505.001` | `5.15.131-android14-11` | ⏳ kernel not supported yet |
| `UD2A.240505.001.A1` | `5.15.131-android14-11` | ⏳ kernel not supported yet |
| `UD2A.240505.001.B1` | `5.15.131-android14-11` | ⏳ kernel not supported yet |
| `UD2A.240505.001.D1` | `5.15.131-android14-11` | ⏳ kernel not supported yet |
| `UD2A.240505.001.W1` | `5.15.131-android14-11` | ⏳ kernel not supported yet |
| `AP2A.240605.024` | `5.15.137-android14-11` | ⏳ kernel not supported yet |
| `AP2A.240605.024.A1` | `5.15.137-android14-11` | ⏳ kernel not supported yet |
| `AP2A.240705.005` | `5.15.137-android14-11` | ⏳ kernel not supported yet |
| `AP2A.240705.005.A1` | `5.15.137-android14-11` | ⏳ kernel not supported yet |
| `AP2A.240805.005.A1` | `5.15.137-android14-11` | ⏳ kernel not supported yet |
| `AP2A.240805.005.C1` | `5.15.137-android14-11` | ⏳ kernel not supported yet |
| `AP2A.240805.005.E1` | `5.15.137-android14-11` | ⏳ kernel not supported yet |
| `AP2A.240905.003.A1` | `5.15.137-android14-11` | ⏳ kernel not supported yet |
| `AP2A.240905.003.C1` | `5.15.137-android14-11` | ⏳ kernel not supported yet |
| `AP2A.240905.003.E1` | `5.15.137-android14-11` | ⏳ kernel not supported yet |
| `AP3A.241005.015` | `5.15.148-android14-11` | ⏳ kernel not supported yet |
| `AP3A.241005.015.A2` | `5.15.148-android14-11` | ⏳ kernel not supported yet |
| `AP3A.241105.007` | `5.15.148-android14-11` | ⏳ kernel not supported yet |
| `AP4A.241205.013` | `5.15.153-android14-11` | ⏳ kernel not supported yet |
| `AP4A.241205.013.B1` | `5.15.153-android14-11` | ⏳ kernel not supported yet |
| `AP4A.241205.013.C1` | `5.15.153-android14-11` | ⏳ kernel not supported yet |
| `AP4A.250105.002` | `5.15.153-android14-11` | ⏳ kernel not supported yet |
| `AP4A.250105.002.B1` | `5.15.153-android14-11` | ⏳ kernel not supported yet |
| `AP4A.250205.002` | `5.15.153-android14-11` | ⏳ kernel not supported yet |
| `AP4A.250205.002.B2` | `5.15.153-android14-11` | ⏳ kernel not supported yet |
| `BP1A.250305.019` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250405.007.B1` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250505.005.B1` | `6.1.99-android14-11` | ✅ static |
| `BP2A.250605.031.A2` | `6.1.124-android14-11` | ✅ static |
| `BP2A.250705.008` | `6.1.124-android14-11` | ✅ static |
| `BP2A.250805.005` | `6.1.124-android14-11` | ✅ static |
| `BP3A.250905.014` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251005.004.B1` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251005.004.B2` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251105.015` | `6.1.134-android14-11` | ✅ static |
| `BP4A.251205.006` | `6.1.145-android14-11` | ✅ static |
| `BP4A.251205.006.E1` | `6.1.145-android14-11` | ✅ static |
| `BP4A.260105.004.E1` | `6.1.145-android14-11` | ✅ static |
| `BP4A.260205.001` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260305.018` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260405.005` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260505.005` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260505.005.A1` | `6.1.145-android14-11` | ✅ static |
| `CP2A.260605.012` | `6.1.157-android14-11` | ✅ static |
| `CP2A.260705.006` | `6.1.157-android14-11` | ✅ static |
| `CP2A.260805.005` | `6.1.157-android14-11` | ✅ device-tested |
| `CP3A.260905.009` | `6.1.162-android14-11` | 🚫 PATCHED |
| `CP3A.261005.005` | `6.1.162-android14-11` | 🚫 PATCHED |
| `CP4A.261105.040.A1` | `6.1.172-android14-11` | 🚫 PATCHED |
| `CP4A.261205.008.B2` | `6.1.172-android14-11` | 🚫 PATCHED |

</details>


### Pixel 8 Pro (`husky`) — build matrix

The seven 6.1 kernel Images are the same as the Pixel 9 series, already verified. Early builds use kernel 5.15, not supported yet.



<details>
<summary>65 builds analysed — 21 supported on kernel 6.1, 4 patched, 40 deferred (kernel 5.15)</summary>

| Build | Kernel | Exploit payload |
|---|---|---|
| `UD1A.230803.022` | `5.15.110-android14-11` | ⏳ kernel not supported yet |
| `UD1A.230803.022.A3` | `5.15.110-android14-11` | ⏳ kernel not supported yet |
| `UD1A.230803.022.A4` | `5.15.110-android14-11` | ⏳ kernel not supported yet |
| `UD1A.230803.022.B1` | `5.15.110-android14-11` | ⏳ kernel not supported yet |
| `UD1A.230803.041` | `5.15.110-android14-11` | ⏳ kernel not supported yet |
| `UD1A.231105.004` | `5.15.110-android14-11` | ⏳ kernel not supported yet |
| `UQ1A.231205.015` | `5.15.110-android14-11` | ⏳ kernel not supported yet |
| `UQ1A.231205.015.A1` | `5.15.110-android14-11` | ⏳ kernel not supported yet |
| `UQ1A.240105.004` | `5.15.110-android14-11` | ⏳ kernel not supported yet |
| `UQ1A.240105.004.A1` | `5.15.110-android14-11` | ⏳ kernel not supported yet |
| `UQ1A.240205.004` | `5.15.110-android14-11` | ⏳ kernel not supported yet |
| `UQ1A.240205.004.A1` | `5.15.110-android14-11` | ⏳ kernel not supported yet |
| `UQ1A.240205.004.B1` | `5.15.110-android14-11` | ⏳ kernel not supported yet |
| `AP1A.240305.019.A1` | `5.15.131-android14-11` | ⏳ kernel not supported yet |
| `AP1A.240405.002` | `5.15.131-android14-11` | ⏳ kernel not supported yet |
| `AP1A.240405.002.B1` | `5.15.131-android14-11` | ⏳ kernel not supported yet |
| `AP1A.240505.004` | `5.15.131-android14-11` | ⏳ kernel not supported yet |
| `AP1A.240505.005` | `5.15.131-android14-11` | ⏳ kernel not supported yet |
| `AP1A.240505.005.A1` | `5.15.131-android14-11` | ⏳ kernel not supported yet |
| `AP1A.240505.005.B1` | `5.15.131-android14-11` | ⏳ kernel not supported yet |
| `AP2A.240605.024` | `5.15.137-android14-11` | ⏳ kernel not supported yet |
| `AP2A.240605.024.A1` | `5.15.137-android14-11` | ⏳ kernel not supported yet |
| `AP2A.240705.005` | `5.15.137-android14-11` | ⏳ kernel not supported yet |
| `AP2A.240705.005.A1` | `5.15.137-android14-11` | ⏳ kernel not supported yet |
| `AP2A.240805.005` | `5.15.137-android14-11` | ⏳ kernel not supported yet |
| `AP2A.240805.005.B1` | `5.15.137-android14-11` | ⏳ kernel not supported yet |
| `AP2A.240805.005.D1` | `5.15.137-android14-11` | ⏳ kernel not supported yet |
| `AP2A.240905.003` | `5.15.137-android14-11` | ⏳ kernel not supported yet |
| `AP2A.240905.003.B1` | `5.15.137-android14-11` | ⏳ kernel not supported yet |
| `AP2A.240905.003.D1` | `5.15.137-android14-11` | ⏳ kernel not supported yet |
| `AP3A.241005.015` | `5.15.148-android14-11` | ⏳ kernel not supported yet |
| `AP3A.241005.015.A2` | `5.15.148-android14-11` | ⏳ kernel not supported yet |
| `AP3A.241105.007` | `5.15.148-android14-11` | ⏳ kernel not supported yet |
| `AP4A.241205.013` | `5.15.153-android14-11` | ⏳ kernel not supported yet |
| `AP4A.241205.013.B1` | `5.15.153-android14-11` | ⏳ kernel not supported yet |
| `AP4A.241205.013.C1` | `5.15.153-android14-11` | ⏳ kernel not supported yet |
| `AP4A.250105.002` | `5.15.153-android14-11` | ⏳ kernel not supported yet |
| `AP4A.250105.002.B1` | `5.15.153-android14-11` | ⏳ kernel not supported yet |
| `AP4A.250205.002` | `5.15.153-android14-11` | ⏳ kernel not supported yet |
| `AP4A.250205.002.B2` | `5.15.153-android14-11` | ⏳ kernel not supported yet |
| `BP1A.250305.019` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250405.007.B1` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250505.005.B1` | `6.1.99-android14-11` | ✅ static |
| `BP2A.250605.031.A2` | `6.1.124-android14-11` | ✅ static |
| `BP2A.250705.008` | `6.1.124-android14-11` | ✅ static |
| `BP2A.250805.005` | `6.1.124-android14-11` | ✅ static |
| `BP3A.250905.014` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251005.004.B1` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251005.004.B2` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251105.015` | `6.1.134-android14-11` | ✅ static |
| `BP4A.251205.006` | `6.1.145-android14-11` | ✅ static |
| `BP4A.251205.006.E1` | `6.1.145-android14-11` | ✅ static |
| `BP4A.260105.004.E1` | `6.1.145-android14-11` | ✅ static |
| `BP4A.260205.001` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260305.018` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260405.005` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260505.005` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260505.005.A1` | `6.1.145-android14-11` | ✅ static |
| `CP2A.260605.012` | `6.1.157-android14-11` | ✅ static |
| `CP2A.260705.006` | `6.1.157-android14-11` | ✅ device-tested |
| `CP2A.260805.005` | `6.1.157-android14-11` | ✅ static |
| `CP3A.260905.009` | `6.1.162-android14-11` | 🚫 PATCHED |
| `CP3A.261005.005` | `6.1.162-android14-11` | 🚫 PATCHED |
| `CP4A.261105.040.A1` | `6.1.172-android14-11` | 🚫 PATCHED |
| `CP4A.261205.008.B2` | `6.1.172-android14-11` | 🚫 PATCHED |

</details>


### Pixel 8 (`shiba`) — build matrix

The seven 6.1 kernel Images are the same as the Pixel 9 series, already verified. Early builds use kernel 5.15, not supported yet.



<details>
<summary>65 builds analysed — 21 supported on kernel 6.1, 4 patched, 40 deferred (kernel 5.15)</summary>

| Build | Kernel | Exploit payload |
|---|---|---|
| `UD1A.230803.022.A5` | `5.15.110-android14-11` | ⏳ kernel not supported yet |
| `UD1A.230803.022.B2` | `5.15.110-android14-11` | ⏳ kernel not supported yet |
| `UD1A.230803.022.C1` | `5.15.110-android14-11` | ⏳ kernel not supported yet |
| `UD1A.230803.022.D1` | `5.15.110-android14-11` | ⏳ kernel not supported yet |
| `UD1A.230803.041` | `5.15.110-android14-11` | ⏳ kernel not supported yet |
| `UD1A.231105.004` | `5.15.110-android14-11` | ⏳ kernel not supported yet |
| `UQ1A.231205.015` | `5.15.110-android14-11` | ⏳ kernel not supported yet |
| `UQ1A.231205.015.A1` | `5.15.110-android14-11` | ⏳ kernel not supported yet |
| `UQ1A.240105.004` | `5.15.110-android14-11` | ⏳ kernel not supported yet |
| `UQ1A.240105.004.A1` | `5.15.110-android14-11` | ⏳ kernel not supported yet |
| `UQ1A.240205.004` | `5.15.110-android14-11` | ⏳ kernel not supported yet |
| `UQ1A.240205.004.A1` | `5.15.110-android14-11` | ⏳ kernel not supported yet |
| `UQ1A.240205.004.B1` | `5.15.110-android14-11` | ⏳ kernel not supported yet |
| `AP1A.240305.019.A1` | `5.15.131-android14-11` | ⏳ kernel not supported yet |
| `AP1A.240405.002` | `5.15.131-android14-11` | ⏳ kernel not supported yet |
| `AP1A.240405.002.B1` | `5.15.131-android14-11` | ⏳ kernel not supported yet |
| `AP1A.240505.004` | `5.15.131-android14-11` | ⏳ kernel not supported yet |
| `AP1A.240505.005` | `5.15.131-android14-11` | ⏳ kernel not supported yet |
| `AP1A.240505.005.A1` | `5.15.131-android14-11` | ⏳ kernel not supported yet |
| `AP1A.240505.005.B1` | `5.15.131-android14-11` | ⏳ kernel not supported yet |
| `AP2A.240605.024` | `5.15.137-android14-11` | ⏳ kernel not supported yet |
| `AP2A.240605.024.A1` | `5.15.137-android14-11` | ⏳ kernel not supported yet |
| `AP2A.240705.005` | `5.15.137-android14-11` | ⏳ kernel not supported yet |
| `AP2A.240705.005.A1` | `5.15.137-android14-11` | ⏳ kernel not supported yet |
| `AP2A.240805.005` | `5.15.137-android14-11` | ⏳ kernel not supported yet |
| `AP2A.240805.005.B1` | `5.15.137-android14-11` | ⏳ kernel not supported yet |
| `AP2A.240805.005.D1` | `5.15.137-android14-11` | ⏳ kernel not supported yet |
| `AP2A.240905.003` | `5.15.137-android14-11` | ⏳ kernel not supported yet |
| `AP2A.240905.003.B1` | `5.15.137-android14-11` | ⏳ kernel not supported yet |
| `AP2A.240905.003.D1` | `5.15.137-android14-11` | ⏳ kernel not supported yet |
| `AP3A.241005.015` | `5.15.148-android14-11` | ⏳ kernel not supported yet |
| `AP3A.241005.015.A2` | `5.15.148-android14-11` | ⏳ kernel not supported yet |
| `AP3A.241105.007` | `5.15.148-android14-11` | ⏳ kernel not supported yet |
| `AP4A.241205.013` | `5.15.153-android14-11` | ⏳ kernel not supported yet |
| `AP4A.241205.013.B1` | `5.15.153-android14-11` | ⏳ kernel not supported yet |
| `AP4A.241205.013.C1` | `5.15.153-android14-11` | ⏳ kernel not supported yet |
| `AP4A.250105.002` | `5.15.153-android14-11` | ⏳ kernel not supported yet |
| `AP4A.250105.002.B1` | `5.15.153-android14-11` | ⏳ kernel not supported yet |
| `AP4A.250205.002` | `5.15.153-android14-11` | ⏳ kernel not supported yet |
| `AP4A.250205.002.B2` | `5.15.153-android14-11` | ⏳ kernel not supported yet |
| `BP1A.250305.019` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250405.007.B1` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250505.005.B1` | `6.1.99-android14-11` | ✅ static |
| `BP2A.250605.031.A2` | `6.1.124-android14-11` | ✅ static |
| `BP2A.250705.008` | `6.1.124-android14-11` | ✅ static |
| `BP2A.250805.005` | `6.1.124-android14-11` | ✅ static |
| `BP3A.250905.014` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251005.004.B1` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251005.004.B2` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251105.015` | `6.1.134-android14-11` | ✅ static |
| `BP4A.251205.006` | `6.1.145-android14-11` | ✅ static |
| `BP4A.251205.006.E1` | `6.1.145-android14-11` | ✅ static |
| `BP4A.260105.004.E1` | `6.1.145-android14-11` | ✅ static |
| `BP4A.260205.001` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260305.018` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260405.005` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260505.005` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260505.005.A1` | `6.1.145-android14-11` | ✅ static |
| `CP2A.260605.012` | `6.1.157-android14-11` | ✅ static |
| `CP2A.260705.006` | `6.1.157-android14-11` | ✅ device-tested |
| `CP2A.260805.005` | `6.1.157-android14-11` | ✅ static |
| `CP3A.260905.009` | `6.1.162-android14-11` | 🚫 PATCHED |
| `CP3A.261005.005` | `6.1.162-android14-11` | 🚫 PATCHED |
| `CP4A.261105.040.A1` | `6.1.172-android14-11` | 🚫 PATCHED |
| `CP4A.261205.008.B2` | `6.1.172-android14-11` | 🚫 PATCHED |

</details>


### Pixel 7a (`lynx`) — build matrix

The seven 6.1 kernel Images are the same as the Pixel 9 series, already verified. The 44 early builds run kernel 5.10, not supported yet.



<details>
<summary>66 builds analysed — 18 supported on kernel 6.1, 4 patched, 44 deferred (kernel 5.10)</summary>

| Build | Kernel | Exploit payload |
|---|---|---|
| `TD4A.221205.042` | `5.10.107-android13-4-00003` | ⏳ kernel not supported yet |
| `TD4A.221205.042.A1` | `5.10.107-android13-4-00003` | ⏳ kernel not supported yet |
| `TD4A.221205.042.B1` | `5.10.107-android13-4-00003` | ⏳ kernel not supported yet |
| `TQ2B.230505.005.A1` | `5.10.149-android13-4-00003` | ⏳ kernel not supported yet |
| `TQ3A.230605.012` | `5.10.157-android13-4-00002` | ⏳ kernel not supported yet |
| `TQ3A.230605.012.A1` | `5.10.157-android13-4-00002` | ⏳ kernel not supported yet |
| `TQ3A.230705.001` | `5.10.157-android13-4-00001` | ⏳ kernel not supported yet |
| `TQ3A.230705.001.A1` | `5.10.157-android13-4-00001` | ⏳ kernel not supported yet |
| `TQ3A.230805.001` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `TQ3A.230805.001.A3` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `TQ3A.230901.001` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `TQ3A.230901.001.C3` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `UP1A.231005.007` | `5.10.157-android13-4-00001` | ⏳ kernel not supported yet |
| `UP1A.231005.007.A1` | `5.10.157-android13-4-00001` | ⏳ kernel not supported yet |
| `UP1A.231105.003` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `UP1A.231105.003.A1` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `UQ1A.231205.015` | `5.10.177-android13-4-00003` | ⏳ kernel not supported yet |
| `UQ1A.231205.015.A1` | `5.10.177-android13-4-00003` | ⏳ kernel not supported yet |
| `UQ1A.240105.004` | `5.10.177-android13-4-00003` | ⏳ kernel not supported yet |
| `UQ1A.240105.004.A1` | `5.10.177-android13-4-00003` | ⏳ kernel not supported yet |
| `UQ1A.240205.002` | `5.10.177-android13-4-00003` | ⏳ kernel not supported yet |
| `UQ1A.240205.002.A1` | `5.10.177-android13-4-00003` | ⏳ kernel not supported yet |
| `UQ1A.240205.002.B1` | `5.10.177-android13-4-00003` | ⏳ kernel not supported yet |
| `AP1A.240305.019.A1` | `5.10.189-android13-4-00012` | ⏳ kernel not supported yet |
| `AP1A.240405.002` | `5.10.189-android13-4-00012` | ⏳ kernel not supported yet |
| `AP1A.240405.002.B1` | `5.10.189-android13-4-00012` | ⏳ kernel not supported yet |
| `AP1A.240505.004` | `5.10.189-android13-4-00012` | ⏳ kernel not supported yet |
| `AP1A.240505.005` | `5.10.189-android13-4-00012` | ⏳ kernel not supported yet |
| `AP1A.240505.005.A1` | `5.10.189-android13-4-00012` | ⏳ kernel not supported yet |
| `AP1A.240505.005.B1` | `5.10.189-android13-4-00012` | ⏳ kernel not supported yet |
| `AP2A.240605.024` | `5.10.198-android13-4-00047` | ⏳ kernel not supported yet |
| `AP2A.240705.004` | `5.10.198-android13-4-00047` | ⏳ kernel not supported yet |
| `AP2A.240805.005` | `5.10.198-android13-4-00050` | ⏳ kernel not supported yet |
| `AP2A.240905.003` | `5.10.198-android13-4-00050` | ⏳ kernel not supported yet |
| `AP3A.241005.015` | `5.10.209-android13-4-00008` | ⏳ kernel not supported yet |
| `AP3A.241005.015.A2` | `5.10.209-android13-4-00008` | ⏳ kernel not supported yet |
| `AP3A.241105.007` | `5.10.209-android13-4-00011` | ⏳ kernel not supported yet |
| `AP4A.241205.013` | `5.10.214-android13-4-00008` | ⏳ kernel not supported yet |
| `AP4A.241205.013.B1` | `5.10.214-android13-4-00008` | ⏳ kernel not supported yet |
| `AP4A.241205.013.C1` | `5.10.214-android13-4-00008` | ⏳ kernel not supported yet |
| `AP4A.250105.002` | `5.10.214-android13-4-00008` | ⏳ kernel not supported yet |
| `AP4A.250105.002.B1` | `5.10.214-android13-4-00008` | ⏳ kernel not supported yet |
| `AP4A.250205.002` | `5.10.214-android13-4-00015` | ⏳ kernel not supported yet |
| `AP4A.250205.002.B2` | `5.10.214-android13-4-00015` | ⏳ kernel not supported yet |
| `BP1A.250305.019` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250405.007.B1` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250505.005.B1` | `6.1.99-android14-11` | ✅ static |
| `BP2A.250605.031.A2` | `6.1.124-android14-11` | ✅ static |
| `BP2A.250705.008` | `6.1.124-android14-11` | ✅ static |
| `BP2A.250805.005` | `6.1.124-android14-11` | ✅ static |
| `BP3A.250905.014` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251005.004.B1` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251005.004.B2` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251105.015` | `6.1.134-android14-11` | ✅ static |
| `BP4A.260105.004.E1` | `6.1.145-android14-11` | ✅ static |
| `BP4A.260205.001` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260305.018` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260405.005` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260505.005` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260505.005.A1` | `6.1.145-android14-11` | ✅ static |
| `CP2A.260605.012` | `6.1.157-android14-11` | ✅ static |
| `CP2A.260705.006` | `6.1.157-android14-11` | ✅ device-tested |
| `CP3A.260905.009` | `6.1.162-android14-11` | 🚫 PATCHED |
| `CP3A.261005.002.A1` | `6.1.162-android14-11` | 🚫 PATCHED |
| `CP4A.261105.040.A1` | `6.1.172-android14-11` | 🚫 PATCHED |
| `CP4A.261205.008.B2` | `6.1.172-android14-11` | 🚫 PATCHED |

</details>


### Pixel 7 Pro (`cheetah`) — build matrix

The seven 6.1 kernel Images are the same as the Pixel 9 series, already verified. The 57 early builds run kernel 5.10, not supported yet.



<details>
<summary>76 builds analysed — 15 supported on kernel 6.1, 4 patched, 57 deferred (kernel 5.10)</summary>

| Build | Kernel | Exploit payload |
|---|---|---|
| `TD1A.220804.009.A2` | `5.10.107-android13-4-00003` | ⏳ kernel not supported yet |
| `TD1A.220804.009.A5` | `5.10.107-android13-4-00003` | ⏳ kernel not supported yet |
| `TD1A.220804.031` | `5.10.107-android13-4-00004` | ⏳ kernel not supported yet |
| `TD1A.221105.001` | `5.10.107-android13-4-00004` | ⏳ kernel not supported yet |
| `TD1A.221105.003` | `5.10.107-android13-4-00004` | ⏳ kernel not supported yet |
| `TD1A.221105.001.A1` | `5.10.107-android13-4-00004` | ⏳ kernel not supported yet |
| `TQ1A.221205.011` | `5.10.107-android13-4-00038` | ⏳ kernel not supported yet |
| `TQ1A.221205.012` | `5.10.107-android13-4-00038` | ⏳ kernel not supported yet |
| `TQ1A.230105.002` | `5.10.107-android13-4-00001` | ⏳ kernel not supported yet |
| `TQ1A.230105.002.A1` | `5.10.107-android13-4-00001` | ⏳ kernel not supported yet |
| `TQ1A.230205.001.A2` | `5.10.107-android13-4-00020` | ⏳ kernel not supported yet |
| `TQ1A.230205.001.D2` | `5.10.107-android13-4-00020` | ⏳ kernel not supported yet |
| `TQ1A.230205.002` | `5.10.107-android13-4-00020` | ⏳ kernel not supported yet |
| `TQ2A.230305.008.A3` | `5.10.149-android13-4-00004` | ⏳ kernel not supported yet |
| `TQ2A.230305.008.C1` | `5.10.149-android13-4-00004` | ⏳ kernel not supported yet |
| `TQ2A.230405.003.E1` | `5.10.149-android13-4-00002` | ⏳ kernel not supported yet |
| `TQ2A.230505.002` | `5.10.149-android13-4-00003` | ⏳ kernel not supported yet |
| `TQ3A.230605.012` | `5.10.157-android13-4-00002` | ⏳ kernel not supported yet |
| `TQ3A.230605.012.A1` | `5.10.157-android13-4-00002` | ⏳ kernel not supported yet |
| `TQ3A.230705.001` | `5.10.157-android13-4-00001` | ⏳ kernel not supported yet |
| `TQ3A.230705.001.A1` | `5.10.157-android13-4-00001` | ⏳ kernel not supported yet |
| `TQ3A.230805.001` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `TQ3A.230805.001.A2` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `TQ3A.230901.001` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `TQ3A.230901.001.C2` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `UP1A.231005.007` | `5.10.157-android13-4-00001` | ⏳ kernel not supported yet |
| `UP1A.231005.007.A1` | `5.10.157-android13-4-00001` | ⏳ kernel not supported yet |
| `UP1A.231105.003` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `UP1A.231105.003.A1` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `UQ1A.231205.015` | `5.10.177-android13-4-00003` | ⏳ kernel not supported yet |
| `UQ1A.231205.015.A1` | `5.10.177-android13-4-00003` | ⏳ kernel not supported yet |
| `UQ1A.240105.004` | `5.10.177-android13-4-00003` | ⏳ kernel not supported yet |
| `UQ1A.240105.004.A1` | `5.10.177-android13-4-00003` | ⏳ kernel not supported yet |
| `UQ1A.240205.002` | `5.10.177-android13-4-00003` | ⏳ kernel not supported yet |
| `UQ1A.240205.002.A1` | `5.10.177-android13-4-00003` | ⏳ kernel not supported yet |
| `UQ1A.240205.002.B1` | `5.10.177-android13-4-00003` | ⏳ kernel not supported yet |
| `AP1A.240305.019.A1` | `5.10.189-android13-4-00012` | ⏳ kernel not supported yet |
| `AP1A.240405.002` | `5.10.189-android13-4-00012` | ⏳ kernel not supported yet |
| `AP1A.240405.002.B1` | `5.10.189-android13-4-00012` | ⏳ kernel not supported yet |
| `AP1A.240505.004` | `5.10.189-android13-4-00012` | ⏳ kernel not supported yet |
| `AP1A.240505.005` | `5.10.189-android13-4-00012` | ⏳ kernel not supported yet |
| `AP1A.240505.005.A1` | `5.10.189-android13-4-00012` | ⏳ kernel not supported yet |
| `AP1A.240505.005.B1` | `5.10.189-android13-4-00012` | ⏳ kernel not supported yet |
| `AP2A.240605.024` | `5.10.198-android13-4-00047` | ⏳ kernel not supported yet |
| `AP2A.240705.004` | `5.10.198-android13-4-00047` | ⏳ kernel not supported yet |
| `AP2A.240805.005` | `5.10.198-android13-4-00050` | ⏳ kernel not supported yet |
| `AP2A.240905.003` | `5.10.198-android13-4-00050` | ⏳ kernel not supported yet |
| `AP3A.241005.015` | `5.10.209-android13-4-00008` | ⏳ kernel not supported yet |
| `AP3A.241005.015.A2` | `5.10.209-android13-4-00008` | ⏳ kernel not supported yet |
| `AP3A.241105.007` | `5.10.209-android13-4-00011` | ⏳ kernel not supported yet |
| `AP4A.241205.013` | `5.10.214-android13-4-00008` | ⏳ kernel not supported yet |
| `AP4A.241205.013.B1` | `5.10.214-android13-4-00008` | ⏳ kernel not supported yet |
| `AP4A.241205.013.C1` | `5.10.214-android13-4-00008` | ⏳ kernel not supported yet |
| `AP4A.250105.002` | `5.10.214-android13-4-00008` | ⏳ kernel not supported yet |
| `AP4A.250105.002.B1` | `5.10.214-android13-4-00008` | ⏳ kernel not supported yet |
| `AP4A.250205.002` | `5.10.214-android13-4-00015` | ⏳ kernel not supported yet |
| `AP4A.250205.002.B2` | `5.10.214-android13-4-00015` | ⏳ kernel not supported yet |
| `BP1A.250305.019` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250405.007.B1` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250505.005.B1` | `6.1.99-android14-11` | ✅ static |
| `BP2A.250605.031.A2` | `6.1.124-android14-11` | ✅ static |
| `BP2A.250705.008` | `6.1.124-android14-11` | ✅ static |
| `BP2A.250805.005` | `6.1.124-android14-11` | ✅ static |
| `BP3A.250905.014` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251005.004.B1` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251005.004.B2` | `6.1.134-android14-11` | ✅ static |
| `BP4A.251205.006` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260305.018` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260405.005` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260405.005.B1` | `6.1.145-android14-11` | ✅ static |
| `CP2A.260605.012` | `6.1.157-android14-11` | ✅ static |
| `CP2A.260705.006` | `6.1.157-android14-11` | ✅ device-tested |
| `CP3A.260905.009` | `6.1.162-android14-11` | 🚫 PATCHED |
| `CP3A.261005.002.A1` | `6.1.162-android14-11` | 🚫 PATCHED |
| `CP4A.261105.040.A1` | `6.1.172-android14-11` | 🚫 PATCHED |
| `CP4A.261205.008.B2` | `6.1.172-android14-11` | 🚫 PATCHED |

</details>


### Pixel 7 (`panther`) — build matrix

The seven 6.1 kernel Images are the same as the Pixel 9 series, already verified. The 57 early builds run kernel 5.10, not supported yet.



<details>
<summary>76 builds analysed — 15 supported on kernel 6.1, 4 patched, 57 deferred (kernel 5.10)</summary>

| Build | Kernel | Exploit payload |
|---|---|---|
| `TD1A.220804.009.A2` | `5.10.107-android13-4-00003` | ⏳ kernel not supported yet |
| `TD1A.220804.009.A5` | `5.10.107-android13-4-00003` | ⏳ kernel not supported yet |
| `TD1A.220804.031` | `5.10.107-android13-4-00004` | ⏳ kernel not supported yet |
| `TD1A.221105.001` | `5.10.107-android13-4-00004` | ⏳ kernel not supported yet |
| `TD1A.221105.003` | `5.10.107-android13-4-00004` | ⏳ kernel not supported yet |
| `TD1A.221105.001.A1` | `5.10.107-android13-4-00004` | ⏳ kernel not supported yet |
| `TQ1A.221205.011` | `5.10.107-android13-4-00038` | ⏳ kernel not supported yet |
| `TQ1A.221205.012` | `5.10.107-android13-4-00038` | ⏳ kernel not supported yet |
| `TQ1A.230105.001.A2` | `5.10.107-android13-4-00001` | ⏳ kernel not supported yet |
| `TQ1A.230105.001.A3` | `5.10.107-android13-4-00001` | ⏳ kernel not supported yet |
| `TQ1A.230205.001.A2` | `5.10.107-android13-4-00020` | ⏳ kernel not supported yet |
| `TQ1A.230205.001.D2` | `5.10.107-android13-4-00020` | ⏳ kernel not supported yet |
| `TQ1A.230205.002` | `5.10.107-android13-4-00020` | ⏳ kernel not supported yet |
| `TQ2A.230305.008` | `5.10.149-android13-4-00004` | ⏳ kernel not supported yet |
| `TQ2A.230305.008.A1` | `5.10.149-android13-4-00004` | ⏳ kernel not supported yet |
| `TQ2A.230405.003.E1` | `5.10.149-android13-4-00002` | ⏳ kernel not supported yet |
| `TQ2A.230505.002` | `5.10.149-android13-4-00003` | ⏳ kernel not supported yet |
| `TQ3A.230605.012` | `5.10.157-android13-4-00002` | ⏳ kernel not supported yet |
| `TQ3A.230605.012.A1` | `5.10.157-android13-4-00002` | ⏳ kernel not supported yet |
| `TQ3A.230705.001` | `5.10.157-android13-4-00001` | ⏳ kernel not supported yet |
| `TQ3A.230705.001.A1` | `5.10.157-android13-4-00001` | ⏳ kernel not supported yet |
| `TQ3A.230805.001` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `TQ3A.230805.001.A2` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `TQ3A.230901.001` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `TQ3A.230901.001.C2` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `UP1A.231005.007` | `5.10.157-android13-4-00001` | ⏳ kernel not supported yet |
| `UP1A.231005.007.A1` | `5.10.157-android13-4-00001` | ⏳ kernel not supported yet |
| `UP1A.231105.003` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `UP1A.231105.003.A1` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `UQ1A.231205.015` | `5.10.177-android13-4-00003` | ⏳ kernel not supported yet |
| `UQ1A.231205.015.A1` | `5.10.177-android13-4-00003` | ⏳ kernel not supported yet |
| `UQ1A.240105.004` | `5.10.177-android13-4-00003` | ⏳ kernel not supported yet |
| `UQ1A.240105.004.A1` | `5.10.177-android13-4-00003` | ⏳ kernel not supported yet |
| `UQ1A.240205.002` | `5.10.177-android13-4-00003` | ⏳ kernel not supported yet |
| `UQ1A.240205.002.A1` | `5.10.177-android13-4-00003` | ⏳ kernel not supported yet |
| `UQ1A.240205.002.B1` | `5.10.177-android13-4-00003` | ⏳ kernel not supported yet |
| `AP1A.240305.019.A1` | `5.10.189-android13-4-00012` | ⏳ kernel not supported yet |
| `AP1A.240405.002` | `5.10.189-android13-4-00012` | ⏳ kernel not supported yet |
| `AP1A.240405.002.B1` | `5.10.189-android13-4-00012` | ⏳ kernel not supported yet |
| `AP1A.240505.004` | `5.10.189-android13-4-00012` | ⏳ kernel not supported yet |
| `AP1A.240505.005` | `5.10.189-android13-4-00012` | ⏳ kernel not supported yet |
| `AP1A.240505.005.A1` | `5.10.189-android13-4-00012` | ⏳ kernel not supported yet |
| `AP1A.240505.005.B1` | `5.10.189-android13-4-00012` | ⏳ kernel not supported yet |
| `AP2A.240605.024` | `5.10.198-android13-4-00047` | ⏳ kernel not supported yet |
| `AP2A.240705.004` | `5.10.198-android13-4-00047` | ⏳ kernel not supported yet |
| `AP2A.240805.005` | `5.10.198-android13-4-00050` | ⏳ kernel not supported yet |
| `AP2A.240905.003` | `5.10.198-android13-4-00050` | ⏳ kernel not supported yet |
| `AP3A.241005.015` | `5.10.209-android13-4-00008` | ⏳ kernel not supported yet |
| `AP3A.241005.015.A2` | `5.10.209-android13-4-00008` | ⏳ kernel not supported yet |
| `AP3A.241105.007` | `5.10.209-android13-4-00011` | ⏳ kernel not supported yet |
| `AP4A.241205.013` | `5.10.214-android13-4-00008` | ⏳ kernel not supported yet |
| `AP4A.241205.013.B1` | `5.10.214-android13-4-00008` | ⏳ kernel not supported yet |
| `AP4A.241205.013.C1` | `5.10.214-android13-4-00008` | ⏳ kernel not supported yet |
| `AP4A.250105.002` | `5.10.214-android13-4-00008` | ⏳ kernel not supported yet |
| `AP4A.250105.002.B1` | `5.10.214-android13-4-00008` | ⏳ kernel not supported yet |
| `AP4A.250205.002` | `5.10.214-android13-4-00015` | ⏳ kernel not supported yet |
| `AP4A.250205.002.B2` | `5.10.214-android13-4-00015` | ⏳ kernel not supported yet |
| `BP1A.250305.019` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250405.007.B1` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250505.005.B1` | `6.1.99-android14-11` | ✅ static |
| `BP2A.250605.031.A2` | `6.1.124-android14-11` | ✅ static |
| `BP2A.250705.008` | `6.1.124-android14-11` | ✅ device-tested |
| `BP2A.250805.005` | `6.1.124-android14-11` | ✅ static |
| `BP3A.250905.014` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251005.004.B1` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251005.004.B2` | `6.1.134-android14-11` | ✅ static |
| `BP4A.251205.006` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260305.018` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260405.005` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260405.005.B1` | `6.1.145-android14-11` | ✅ static |
| `CP2A.260605.012` | `6.1.157-android14-11` | ✅ static |
| `CP2A.260705.006` | `6.1.157-android14-11` | ✅ device-tested |
| `CP3A.260905.009` | `6.1.162-android14-11` | 🚫 PATCHED |
| `CP3A.261005.002.A1` | `6.1.162-android14-11` | 🚫 PATCHED |
| `CP4A.261105.040.A1` | `6.1.172-android14-11` | 🚫 PATCHED |
| `CP4A.261205.008.B2` | `6.1.172-android14-11` | 🚫 PATCHED |

</details>


### Pixel 6a (`bluejay`) — build matrix

bluejay only publishes Android 16/17 builds, so the whole list is on kernel 6.1; the Images are the same as the Pixel 9 series, already verified.



<details>
<summary>18 builds analysed — 14 supported on kernel 6.1, 4 patched, none deferred</summary>

| Build | Kernel | Exploit payload |
|---|---|---|
| `BP2A.250705.008` | `6.1.124-android14-11` | ✅ static |
| `BP2A.250705.008.A1` | `6.1.124-android14-11` | ✅ static |
| `BP3A.250905.014` | `6.1.134-android14-11` | ✅ static |
| `BP4A.251205.006` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260305.018` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260305.018.A1` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260405.003.A1` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260405.005` | `6.1.145-android14-11` | ✅ device-tested |
| `CP1A.260405.005.B1` | `6.1.145-android14-11` | ✅ static |
| `CP2A.260605.012` | `6.1.157-android14-11` | ✅ static |
| `CP2A.260605.012.A1` | `6.1.157-android14-11` | ✅ static |
| `CP2A.260605.012.B1` | `6.1.157-android14-11` | ✅ static |
| `CP2A.260705.006` | `6.1.157-android14-11` | ✅ device-tested |
| `CP2A.260705.006.A1` | `6.1.157-android14-11` | ✅ static |
| `CP3A.260905.009` | `6.1.162-android14-11` | 🚫 PATCHED |
| `CP3A.261005.002.A1` | `6.1.162-android14-11` | 🚫 PATCHED |
| `CP4A.261105.040.A1` | `6.1.172-android14-11` | 🚫 PATCHED |
| `CP4A.261205.008.B2` | `6.1.172-android14-11` | 🚫 PATCHED |

</details>


### Pixel 6 (`oriole`) — build matrix

The seven 6.1 kernel Images are the same as the Pixel 9 series, already verified. The 71 early builds run kernel 5.10, not supported yet.



<details>
<summary>90 builds analysed — 16 supported on kernel 6.1, 3 patched, 71 deferred (kernel 5.10)</summary>

| Build | Kernel | Exploit payload |
|---|---|---|
| `SD1A.210817.015.A4` | `5.10.43-android12-9-00002` | ⏳ kernel not supported yet |
| `SD1A.210817.019.B1` | `5.10.43-android12-9-00002` | ⏳ kernel not supported yet |
| `SD1A.210817.019.C2` | `5.10.43-android12-9-00002` | ⏳ kernel not supported yet |
| `SD1A.210817.019.C4` | `5.10.43-android12-9-00002` | ⏳ kernel not supported yet |
| `SD1A.210817.036` | `5.10.43-android12-9-00001` | ⏳ kernel not supported yet |
| `SD1A.210817.036.A8` | `5.10.43-android12-9-00001` | ⏳ kernel not supported yet |
| `SD1A.210817.037` | `5.10.43-android12-9-00001` | ⏳ kernel not supported yet |
| `SD1A.210817.037.A1` | `5.10.43-android12-9-00001` | ⏳ kernel not supported yet |
| `SQ1D.220105.007` | `5.10.43-android12-9-00005` | ⏳ kernel not supported yet |
| `SQ1D.220205.003` | `5.10.43-android12-9-00007` | ⏳ kernel not supported yet |
| `SQ1D.220205.004` | `5.10.43-android12-9-00007` | ⏳ kernel not supported yet |
| `SP2A.220305.013.A3` | `5.10.66-android12-9-00001` | ⏳ kernel not supported yet |
| `SP2A.220405.004` | `5.10.66-android12-9-00001` | ⏳ kernel not supported yet |
| `SP2A.220505.002` | `5.10.66-android12-9-00007` | ⏳ kernel not supported yet |
| `SQ3A.220605.009.A1` | `5.10.81-android12-9-00071` | ⏳ kernel not supported yet |
| `SQ3A.220605.009.B1` | `5.10.81-android12-9-00071` | ⏳ kernel not supported yet |
| `SQ3A.220705.001.B1` | `5.10.81-android12-9-00001` | ⏳ kernel not supported yet |
| `SQ3A.220705.003` | `5.10.81-android12-9-00001` | ⏳ kernel not supported yet |
| `SQ3A.220705.003.A1` | `5.10.81-android12-9-00001` | ⏳ kernel not supported yet |
| `SQ3A.220705.003.A3` | `5.10.81-android12-9-00001` | ⏳ kernel not supported yet |
| `SQ3A.220705.004.A1` | `5.10.81-android12-9-00001` | ⏳ kernel not supported yet |
| `SQ3A.220705.004` | `5.10.81-android12-9-00001` | ⏳ kernel not supported yet |
| `SQ3A.220705.001.B2` | `5.10.81-android12-9-00001` | ⏳ kernel not supported yet |
| `TP1A.220624.021` | `5.10.107-android13-4-00008` | ⏳ kernel not supported yet |
| `TP1A.220905.004` | `5.10.107-android13-4-00008` | ⏳ kernel not supported yet |
| `TP1A.220905.004.A1` | `5.10.107-android13-4-00008` | ⏳ kernel not supported yet |
| `TP1A.221005.002` | `5.10.107-android13-4-00004` | ⏳ kernel not supported yet |
| `TP1A.221105.002` | `5.10.107-android13-4-00004` | ⏳ kernel not supported yet |
| `TQ1A.221205.011` | `5.10.107-android13-4-00038` | ⏳ kernel not supported yet |
| `TQ1A.230105.002` | `5.10.107-android13-4-00001` | ⏳ kernel not supported yet |
| `TQ1A.230205.001.D2` | `5.10.107-android13-4-00020` | ⏳ kernel not supported yet |
| `TQ1A.230205.002` | `5.10.107-android13-4-00020` | ⏳ kernel not supported yet |
| `TQ2A.230305.008.E1` | `5.10.149-android13-4-00004` | ⏳ kernel not supported yet |
| `TQ2A.230305.008.F1` | `5.10.149-android13-4-00004` | ⏳ kernel not supported yet |
| `TQ2A.230405.003.E1` | `5.10.149-android13-4-00002` | ⏳ kernel not supported yet |
| `TQ2A.230405.003.G1` | `5.10.149-android13-4-00002` | ⏳ kernel not supported yet |
| `TQ2A.230505.002` | `5.10.149-android13-4-00003` | ⏳ kernel not supported yet |
| `TQ2A.230505.002.G1` | `5.10.149-android13-4-00003` | ⏳ kernel not supported yet |
| `TQ3A.230605.010` | `5.10.157-android13-4-00002` | ⏳ kernel not supported yet |
| `TQ3A.230605.010.A1` | `5.10.157-android13-4-00002` | ⏳ kernel not supported yet |
| `TQ3A.230705.001` | `5.10.157-android13-4-00001` | ⏳ kernel not supported yet |
| `TQ3A.230705.001.A1` | `5.10.157-android13-4-00001` | ⏳ kernel not supported yet |
| `TQ3A.230805.001` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `TQ3A.230805.001.A1` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `TQ3A.230805.001.A2` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `TQ3A.230901.001` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `TQ3A.230901.001.C1` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `TQ3A.230901.001.C2` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `UP1A.231005.007` | `5.10.157-android13-4-00001` | ⏳ kernel not supported yet |
| `UP1A.231005.007.A1` | `5.10.157-android13-4-00001` | ⏳ kernel not supported yet |
| `UP1A.231105.003` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `UP1A.231105.003.A1` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `UQ1A.231205.015` | `5.10.177-android13-4-00003` | ⏳ kernel not supported yet |
| `UQ1A.240105.002` | `5.10.177-android13-4-00003` | ⏳ kernel not supported yet |
| `UQ1A.240205.002` | `5.10.177-android13-4-00003` | ⏳ kernel not supported yet |
| `AP1A.240305.019.A1` | `5.10.189-android13-4-00012` | ⏳ kernel not supported yet |
| `AP1A.240405.002` | `5.10.189-android13-4-00012` | ⏳ kernel not supported yet |
| `AP1A.240505.004` | `5.10.189-android13-4-00012` | ⏳ kernel not supported yet |
| `AP2A.240605.024` | `5.10.198-android13-4-00047` | ⏳ kernel not supported yet |
| `AP2A.240705.004` | `5.10.198-android13-4-00047` | ⏳ kernel not supported yet |
| `AP2A.240805.005.F1` | `5.10.198-android13-4-00050` | ⏳ kernel not supported yet |
| `AP2A.240905.003.F1` | `5.10.198-android13-4-00050` | ⏳ kernel not supported yet |
| `AP3A.241005.015` | `5.10.209-android13-4-00008` | ⏳ kernel not supported yet |
| `AP3A.241005.015.A2` | `5.10.209-android13-4-00008` | ⏳ kernel not supported yet |
| `AP3A.241105.007` | `5.10.209-android13-4-00011` | ⏳ kernel not supported yet |
| `AP4A.241205.013` | `5.10.214-android13-4-00008` | ⏳ kernel not supported yet |
| `AP4A.241205.013.A2` | `5.10.214-android13-4-00008` | ⏳ kernel not supported yet |
| `AP4A.250105.002` | `5.10.214-android13-4-00008` | ⏳ kernel not supported yet |
| `AP4A.250105.002.A1` | `5.10.214-android13-4-00008` | ⏳ kernel not supported yet |
| `AP4A.250205.002` | `5.10.214-android13-4-00015` | ⏳ kernel not supported yet |
| `AP4A.250205.002.A1` | `5.10.214-android13-4-00015` | ⏳ kernel not supported yet |
| `BP1A.250305.019` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250405.007` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250505.005` | `6.1.99-android14-11` | ✅ static |
| `BP2A.250605.031.A2` | `6.1.124-android14-11` | ✅ static |
| `BP2A.250605.031.A5` | `6.1.124-android14-11` | ✅ static |
| `BP3A.250905.014` | `6.1.134-android14-11` | ✅ static |
| `BP4A.251205.006` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260305.018` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260305.018.A1` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260405.003.A1` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260405.005` | `6.1.145-android14-11` | ✅ static |
| `CP2A.260605.012` | `6.1.157-android14-11` | ✅ static |
| `CP2A.260605.012.A1` | `6.1.157-android14-11` | ✅ static |
| `CP2A.260605.012.B1` | `6.1.157-android14-11` | ✅ static |
| `CP2A.260705.006` | `6.1.157-android14-11` | ✅ device-tested |
| `CP2A.260705.006.A1` | `6.1.157-android14-11` | ✅ static |
| `CP3A.260905.009` | `6.1.162-android14-11` | 🚫 PATCHED |
| `CP3A.261005.002.A1` | `6.1.162-android14-11` | 🚫 PATCHED |
| `CP3A.261005.002.A2` | `6.1.162-android14-11` | 🚫 PATCHED |

</details>


### Pixel 6 Pro (`raven`) — build matrix

The seven 6.1 kernel Images are the same as the Pixel 9 series, already verified. The 71 early builds run kernel 5.10, not supported yet.



<details>
<summary>90 builds analysed — 16 supported on kernel 6.1, 3 patched, 71 deferred (kernel 5.10)</summary>

| Build | Kernel | Exploit payload |
|---|---|---|
| `SD1A.210817.015.A4` | `5.10.43-android12-9-00002` | ⏳ kernel not supported yet |
| `SD1A.210817.019.B1` | `5.10.43-android12-9-00002` | ⏳ kernel not supported yet |
| `SD1A.210817.019.C2` | `5.10.43-android12-9-00002` | ⏳ kernel not supported yet |
| `SD1A.210817.019.C4` | `5.10.43-android12-9-00002` | ⏳ kernel not supported yet |
| `SD1A.210817.036` | `5.10.43-android12-9-00001` | ⏳ kernel not supported yet |
| `SD1A.210817.036.A8` | `5.10.43-android12-9-00001` | ⏳ kernel not supported yet |
| `SD1A.210817.037` | `5.10.43-android12-9-00001` | ⏳ kernel not supported yet |
| `SD1A.210817.037.A1` | `5.10.43-android12-9-00001` | ⏳ kernel not supported yet |
| `SQ1D.220105.007` | `5.10.43-android12-9-00005` | ⏳ kernel not supported yet |
| `SQ1D.220205.003` | `5.10.43-android12-9-00007` | ⏳ kernel not supported yet |
| `SQ1D.220205.004` | `5.10.43-android12-9-00007` | ⏳ kernel not supported yet |
| `SP2A.220305.013.A3` | `5.10.66-android12-9-00001` | ⏳ kernel not supported yet |
| `SP2A.220405.004` | `5.10.66-android12-9-00001` | ⏳ kernel not supported yet |
| `SP2A.220505.002` | `5.10.66-android12-9-00007` | ⏳ kernel not supported yet |
| `SQ3A.220605.009.A1` | `5.10.81-android12-9-00071` | ⏳ kernel not supported yet |
| `SQ3A.220605.009.B1` | `5.10.81-android12-9-00071` | ⏳ kernel not supported yet |
| `SQ3A.220705.001.B1` | `5.10.81-android12-9-00001` | ⏳ kernel not supported yet |
| `SQ3A.220705.003` | `5.10.81-android12-9-00001` | ⏳ kernel not supported yet |
| `SQ3A.220705.003.A1` | `5.10.81-android12-9-00001` | ⏳ kernel not supported yet |
| `SQ3A.220705.003.A3` | `5.10.81-android12-9-00001` | ⏳ kernel not supported yet |
| `SQ3A.220705.004.A1` | `5.10.81-android12-9-00001` | ⏳ kernel not supported yet |
| `SQ3A.220705.004` | `5.10.81-android12-9-00001` | ⏳ kernel not supported yet |
| `SQ3A.220705.001.B2` | `5.10.81-android12-9-00001` | ⏳ kernel not supported yet |
| `TP1A.220624.021` | `5.10.107-android13-4-00008` | ⏳ kernel not supported yet |
| `TP1A.220905.004` | `5.10.107-android13-4-00008` | ⏳ kernel not supported yet |
| `TP1A.220905.004.A1` | `5.10.107-android13-4-00008` | ⏳ kernel not supported yet |
| `TP1A.221005.002` | `5.10.107-android13-4-00004` | ⏳ kernel not supported yet |
| `TP1A.221105.002` | `5.10.107-android13-4-00004` | ⏳ kernel not supported yet |
| `TQ1A.221205.011` | `5.10.107-android13-4-00038` | ⏳ kernel not supported yet |
| `TQ1A.230105.002` | `5.10.107-android13-4-00001` | ⏳ kernel not supported yet |
| `TQ1A.230205.001.D2` | `5.10.107-android13-4-00020` | ⏳ kernel not supported yet |
| `TQ1A.230205.002` | `5.10.107-android13-4-00020` | ⏳ kernel not supported yet |
| `TQ2A.230305.008.E1` | `5.10.149-android13-4-00004` | ⏳ kernel not supported yet |
| `TQ2A.230305.008.F1` | `5.10.149-android13-4-00004` | ⏳ kernel not supported yet |
| `TQ2A.230405.003.E1` | `5.10.149-android13-4-00002` | ⏳ kernel not supported yet |
| `TQ2A.230405.003.G1` | `5.10.149-android13-4-00002` | ⏳ kernel not supported yet |
| `TQ2A.230505.002` | `5.10.149-android13-4-00003` | ⏳ kernel not supported yet |
| `TQ2A.230505.002.G1` | `5.10.149-android13-4-00003` | ⏳ kernel not supported yet |
| `TQ3A.230605.010` | `5.10.157-android13-4-00002` | ⏳ kernel not supported yet |
| `TQ3A.230605.010.A1` | `5.10.157-android13-4-00002` | ⏳ kernel not supported yet |
| `TQ3A.230705.001` | `5.10.157-android13-4-00001` | ⏳ kernel not supported yet |
| `TQ3A.230705.001.A1` | `5.10.157-android13-4-00001` | ⏳ kernel not supported yet |
| `TQ3A.230805.001` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `TQ3A.230805.001.A1` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `TQ3A.230805.001.A2` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `TQ3A.230901.001` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `TQ3A.230901.001.C1` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `TQ3A.230901.001.C2` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `UP1A.231005.007` | `5.10.157-android13-4-00001` | ⏳ kernel not supported yet |
| `UP1A.231005.007.A1` | `5.10.157-android13-4-00001` | ⏳ kernel not supported yet |
| `UP1A.231105.003` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `UP1A.231105.003.A1` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `UQ1A.231205.015` | `5.10.177-android13-4-00003` | ⏳ kernel not supported yet |
| `UQ1A.240105.002` | `5.10.177-android13-4-00003` | ⏳ kernel not supported yet |
| `UQ1A.240205.002` | `5.10.177-android13-4-00003` | ⏳ kernel not supported yet |
| `AP1A.240305.019.A1` | `5.10.189-android13-4-00012` | ⏳ kernel not supported yet |
| `AP1A.240405.002` | `5.10.189-android13-4-00012` | ⏳ kernel not supported yet |
| `AP1A.240505.004` | `5.10.189-android13-4-00012` | ⏳ kernel not supported yet |
| `AP2A.240605.024` | `5.10.198-android13-4-00047` | ⏳ kernel not supported yet |
| `AP2A.240705.004` | `5.10.198-android13-4-00047` | ⏳ kernel not supported yet |
| `AP2A.240805.005.F1` | `5.10.198-android13-4-00050` | ⏳ kernel not supported yet |
| `AP2A.240905.003.F1` | `5.10.198-android13-4-00050` | ⏳ kernel not supported yet |
| `AP3A.241005.015` | `5.10.209-android13-4-00008` | ⏳ kernel not supported yet |
| `AP3A.241005.015.A2` | `5.10.209-android13-4-00008` | ⏳ kernel not supported yet |
| `AP3A.241105.007` | `5.10.209-android13-4-00011` | ⏳ kernel not supported yet |
| `AP4A.241205.013` | `5.10.214-android13-4-00008` | ⏳ kernel not supported yet |
| `AP4A.241205.013.A2` | `5.10.214-android13-4-00008` | ⏳ kernel not supported yet |
| `AP4A.250105.002` | `5.10.214-android13-4-00008` | ⏳ kernel not supported yet |
| `AP4A.250105.002.A1` | `5.10.214-android13-4-00008` | ⏳ kernel not supported yet |
| `AP4A.250205.002` | `5.10.214-android13-4-00015` | ⏳ kernel not supported yet |
| `AP4A.250205.002.A1` | `5.10.214-android13-4-00015` | ⏳ kernel not supported yet |
| `BP1A.250305.019` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250405.007` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250505.005` | `6.1.99-android14-11` | ✅ static |
| `BP2A.250605.031.A2` | `6.1.124-android14-11` | ✅ static |
| `BP2A.250605.031.A5` | `6.1.124-android14-11` | ✅ static |
| `BP3A.250905.014` | `6.1.134-android14-11` | ✅ static |
| `BP4A.251205.006` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260305.018` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260305.018.A1` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260405.003.A1` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260405.005` | `6.1.145-android14-11` | ✅ static |
| `CP2A.260605.012` | `6.1.157-android14-11` | ✅ static |
| `CP2A.260605.012.A1` | `6.1.157-android14-11` | ✅ static |
| `CP2A.260605.012.B1` | `6.1.157-android14-11` | ✅ static |
| `CP2A.260705.006` | `6.1.157-android14-11` | ✅ device-tested |
| `CP2A.260705.006.A1` | `6.1.157-android14-11` | ✅ static |
| `CP3A.260905.009` | `6.1.162-android14-11` | 🚫 PATCHED |
| `CP3A.261005.002.A1` | `6.1.162-android14-11` | 🚫 PATCHED |
| `CP3A.261005.002.A2` | `6.1.162-android14-11` | 🚫 PATCHED |

</details>


### Pixel Fold (`felix`) — build matrix

The seven 6.1 kernel Images are the same as the Pixel 9 series, already verified. The 45 early builds run kernel 5.10, not supported yet.



<details>
<summary>68 builds analysed — 19 supported on kernel 6.1, 4 patched, 45 deferred (kernel 5.10)</summary>

| Build | Kernel | Exploit payload |
|---|---|---|
| `TD3A.230203.070.A1` | `5.10.149-android13-4-00004` | ⏳ kernel not supported yet |
| `TQ3C.230605.010.C1` | `5.10.157-android13-4-00002` | ⏳ kernel not supported yet |
| `TQ3C.230605.010.C2` | `5.10.157-android13-4-00002` | ⏳ kernel not supported yet |
| `TQ3C.230605.010.D1` | `5.10.157-android13-4-00002` | ⏳ kernel not supported yet |
| `TQ3C.230705.001.B1` | `5.10.157-android13-4-00001` | ⏳ kernel not supported yet |
| `TQ3C.230705.001.C1` | `5.10.157-android13-4-00001` | ⏳ kernel not supported yet |
| `TQ3C.230705.001.C2` | `5.10.157-android13-4-00001` | ⏳ kernel not supported yet |
| `TQ3C.230805.001.A3` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `TQ3C.230805.001.A4` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `TQ3C.230805.001.B2` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `TQ3C.230901.001.A1` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `TQ3C.230901.001.A2` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `TQ3C.230901.001.B1` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `UP1A.231005.007` | `5.10.157-android13-4-00001` | ⏳ kernel not supported yet |
| `UP1A.231005.007.A1` | `5.10.157-android13-4-00001` | ⏳ kernel not supported yet |
| `UP1A.231105.003` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `UP1A.231105.003.A1` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `UQ1A.231205.015` | `5.10.177-android13-4-00003` | ⏳ kernel not supported yet |
| `UQ1A.231205.015.A1` | `5.10.177-android13-4-00003` | ⏳ kernel not supported yet |
| `UQ1A.240105.004` | `5.10.177-android13-4-00003` | ⏳ kernel not supported yet |
| `UQ1A.240105.004.A1` | `5.10.177-android13-4-00003` | ⏳ kernel not supported yet |
| `UQ1A.240205.002` | `5.10.177-android13-4-00003` | ⏳ kernel not supported yet |
| `UQ1A.240205.002.A1` | `5.10.177-android13-4-00003` | ⏳ kernel not supported yet |
| `UQ1A.240205.002.B1` | `5.10.177-android13-4-00003` | ⏳ kernel not supported yet |
| `AP1A.240305.019.A1` | `5.10.189-android13-4-00012` | ⏳ kernel not supported yet |
| `AP1A.240405.002.A1` | `5.10.189-android13-4-00012` | ⏳ kernel not supported yet |
| `AP1A.240405.002.A2` | `5.10.189-android13-4-00012` | ⏳ kernel not supported yet |
| `AP1A.240505.004` | `5.10.189-android13-4-00012` | ⏳ kernel not supported yet |
| `AP1A.240505.005` | `5.10.189-android13-4-00012` | ⏳ kernel not supported yet |
| `AP1A.240505.005.A1` | `5.10.189-android13-4-00012` | ⏳ kernel not supported yet |
| `AP1A.240505.005.B1` | `5.10.189-android13-4-00012` | ⏳ kernel not supported yet |
| `AP2A.240605.024` | `5.10.198-android13-4-00047` | ⏳ kernel not supported yet |
| `AP2A.240705.004` | `5.10.198-android13-4-00047` | ⏳ kernel not supported yet |
| `AP2A.240805.005` | `5.10.198-android13-4-00050` | ⏳ kernel not supported yet |
| `AP2A.240905.003` | `5.10.198-android13-4-00050` | ⏳ kernel not supported yet |
| `AP3A.241005.015` | `5.10.209-android13-4-00008` | ⏳ kernel not supported yet |
| `AP3A.241005.015.A2` | `5.10.209-android13-4-00008` | ⏳ kernel not supported yet |
| `AP3A.241105.007` | `5.10.209-android13-4-00011` | ⏳ kernel not supported yet |
| `AP4A.241205.013` | `5.10.214-android13-4-00008` | ⏳ kernel not supported yet |
| `AP4A.241205.013.B1` | `5.10.214-android13-4-00008` | ⏳ kernel not supported yet |
| `AP4A.241205.013.C1` | `5.10.214-android13-4-00008` | ⏳ kernel not supported yet |
| `AP4A.250105.002` | `5.10.214-android13-4-00008` | ⏳ kernel not supported yet |
| `AP4A.250105.002.B1` | `5.10.214-android13-4-00008` | ⏳ kernel not supported yet |
| `AP4A.250205.002` | `5.10.214-android13-4-00015` | ⏳ kernel not supported yet |
| `AP4A.250205.002.B2` | `5.10.214-android13-4-00015` | ⏳ kernel not supported yet |
| `BP1A.250305.019` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250405.007.B1` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250505.005.B1` | `6.1.99-android14-11` | ✅ static |
| `BP2A.250605.031.A2` | `6.1.124-android14-11` | ✅ static |
| `BP2A.250705.008` | `6.1.124-android14-11` | ✅ static |
| `BP2A.250805.005` | `6.1.124-android14-11` | ✅ static |
| `BP3A.250905.014` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251005.004.B1` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251005.004.B2` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251105.015` | `6.1.134-android14-11` | ✅ static |
| `BP4A.251205.006` | `6.1.145-android14-11` | ✅ static |
| `BP4A.260105.004.E1` | `6.1.145-android14-11` | ✅ static |
| `BP4A.260205.001` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260305.018` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260405.005` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260505.005` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260505.005.A1` | `6.1.145-android14-11` | ✅ static |
| `CP2A.260605.012` | `6.1.157-android14-11` | ✅ device-tested |
| `CP2A.260705.006` | `6.1.157-android14-11` | ✅ static |
| `CP3A.260905.009` | `6.1.162-android14-11` | 🚫 PATCHED |
| `CP3A.261005.002.A1` | `6.1.162-android14-11` | 🚫 PATCHED |
| `CP4A.261105.040.A1` | `6.1.172-android14-11` | 🚫 PATCHED |
| `CP4A.261205.008.B2` | `6.1.172-android14-11` | 🚫 PATCHED |

</details>


### Pixel Tablet (`tangorpro`) — build matrix

The seven 6.1 kernel Images are the same as the Pixel 9 series, already verified. The 22 early builds run kernel 5.10, not supported yet.



<details>
<summary>43 builds analysed — 17 supported on kernel 6.1, 4 patched, 22 deferred (kernel 5.10)</summary>

| Build | Kernel | Exploit payload |
|---|---|---|
| `TD2A.230203.028` | `5.10.149-android13-4-00002` | ⏳ kernel not supported yet |
| `TQ3A.230605.009.A1` | `5.10.157-android13-4-00002` | ⏳ kernel not supported yet |
| `TQ3A.230705.001.B4` | `5.10.157-android13-4-00001` | ⏳ kernel not supported yet |
| `TQ3A.230805.001.B1` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `TQ3A.230901.001.B1` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `UP1A.231005.007` | `5.10.157-android13-4-00001` | ⏳ kernel not supported yet |
| `UP1A.231105.003` | `5.10.157-android13-4-00003` | ⏳ kernel not supported yet |
| `UQ1A.231205.015` | `5.10.177-android13-4-00003` | ⏳ kernel not supported yet |
| `UQ1A.240105.002` | `5.10.177-android13-4-00003` | ⏳ kernel not supported yet |
| `UQ1A.240205.002` | `5.10.177-android13-4-00003` | ⏳ kernel not supported yet |
| `AP1A.240305.019.A1` | `5.10.189-android13-4-00012` | ⏳ kernel not supported yet |
| `AP1A.240405.002` | `5.10.189-android13-4-00012` | ⏳ kernel not supported yet |
| `AP1A.240505.004` | `5.10.189-android13-4-00012` | ⏳ kernel not supported yet |
| `AP2A.240605.024` | `5.10.198-android13-4-00047` | ⏳ kernel not supported yet |
| `AP2A.240705.004` | `5.10.198-android13-4-00047` | ⏳ kernel not supported yet |
| `AP2A.240805.005` | `5.10.198-android13-4-00050` | ⏳ kernel not supported yet |
| `AP2A.240905.003` | `5.10.198-android13-4-00050` | ⏳ kernel not supported yet |
| `AP3A.241005.015` | `5.10.209-android13-4-00008` | ⏳ kernel not supported yet |
| `AP3A.241105.007` | `5.10.209-android13-4-00011` | ⏳ kernel not supported yet |
| `AP4A.241205.013` | `5.10.214-android13-4-00008` | ⏳ kernel not supported yet |
| `AP4A.250105.002` | `5.10.214-android13-4-00008` | ⏳ kernel not supported yet |
| `AP4A.250205.002` | `5.10.214-android13-4-00015` | ⏳ kernel not supported yet |
| `BP1A.250305.020.T2` | `6.1.99-android14-11` | ✅ static |
| `BP1A.250405.007` | `6.1.99-android14-11` | ✅ device-tested |
| `BP1A.250505.005` | `6.1.99-android14-11` | ✅ static |
| `BP2A.250605.031.A2` | `6.1.124-android14-11` | ✅ static |
| `BP2A.250705.008` | `6.1.124-android14-11` | ✅ static |
| `BP2A.250805.005` | `6.1.124-android14-11` | ✅ static |
| `BP3A.250905.014.A1` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251005.004.A2` | `6.1.134-android14-11` | ✅ static |
| `BP3A.251105.013.A1` | `6.1.134-android14-11` | ✅ static |
| `BP4A.251205.006` | `6.1.145-android14-11` | ✅ static |
| `BP4A.260105.004.E1` | `6.1.145-android14-11` | ✅ static |
| `BP4A.260205.001` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260305.018` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260405.005` | `6.1.145-android14-11` | ✅ static |
| `CP1A.260505.005` | `6.1.145-android14-11` | ✅ static |
| `CP2A.260605.012` | `6.1.157-android14-11` | ✅ static |
| `CP2A.260705.006` | `6.1.157-android14-11` | ✅ device-tested |
| `CP3A.260905.009` | `6.1.162-android14-11` | 🚫 PATCHED |
| `CP3A.261005.002.A1` | `6.1.162-android14-11` | 🚫 PATCHED |
| `CP4A.261105.040.A1` | `6.1.172-android14-11` | 🚫 PATCHED |
| `CP4A.261205.008.B2` | `6.1.172-android14-11` | 🚫 PATCHED |

</details>


---

## Prerequisites

1. A supported Google Pixel device listed in the table above.
2. **Shizuku** installed and running via ADB (`adb shell sh /sdcard/Android/data/rikka.shizuku/starter.sh` or Wireless Debugging).
3. **[KernelSU Next Manager](https://github.com/KernelSU-Next/KernelSU-Next/releases/latest)** installed on the device to manage root permissions granted to apps.

---

## Building from Source

To compile the entire project (native helper, exploit payloads for all targets, and the final debug APK):

### Build Requirements
- Android NDK r25+ (`ANDROID_NDK_HOME` set or present in Android SDK)
- macOS (arm64/x86_64) or Linux (x86_64) host
- Java 17+ and Gradle Wrapper

### Build Command
```bash
./build-all.sh
```

The compiled APK will be generated at:
`app/build/outputs/apk/debug/app-debug.apk`

To install it on a connected device via ADB:
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

⚠️ Keep in mind that the exploit does not have a 100% success rate. Many users have had to try more than 20 times. Many report higher success by opening the app immediately after a reboot, while others find better results 10–40 minutes after rebooting.

🚨 If you root your phone, you might run into trouble making payments with Google Wallet and using RCS messages. Once you unroot, you'll have to wait a couple of days before everything works properly again.

---

## Credits

- Exploit: [NebuSec IonStack](https://github.com/NebuSec/CyberMeowfia)
- CVE-2026-98260 timer payloads: [alex193a/Pixel-Timer](https://github.com/alex193a/Pixel-Timer)
- App architecture: Inspired and adapted from [Root My Galaxy](https://github.com/BuSung-dev/Root-My-Galaxy)
- KernelSU Next (https://github.com/KernelSU-Next/KernelSU-Next)
