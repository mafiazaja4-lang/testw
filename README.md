# Universal Sleep Override (NeoForge 1.21.1, Java 21)

Mod sisi server yang membatalkan larangan tidur dari mod lain tanpa mengubah JAR atau konfigurasi mod tersebut.

> **Status: belum pernah di-build atau dijalankan.** Lihat "Hasil pengujian".

## Cara mendapatkan JAR

**Lewat GitHub (tanpa memasang apa pun):**
1. Buat repository baru, unggah seluruh isi folder ini (termasuk folder `.github`).
2. Buka tab **Actions** dan tunggu "Build and test" selesai.
3. Unduh artifact `universal_sleep_override-jar`. Cek juga apakah langkah GameTest berwarna hijau.

**Di komputer sendiri (perlu JDK 21 dan internet):**

    ./gradlew build              # Windows: gradlew.bat build
    ./gradlew runGameTestServer  # pengujian di server Minecraft

JAR berada di `build/libs/universal_sleep_override-1.0.0.jar`. Salin ke folder `mods`.
Singleplayer: pasang di client. Multiplayer: cukup di server.

## Metode override

| Tingkat | Mekanisme | Menangani |
|---|---|---|
| 1 | `CanPlayerSleepEvent`, `CanContinueSleepingEvent` (LOWEST) | Penolakan lewat event |
| 1 | `PlayerInteractEvent.RightClickBlock` (LOWEST, menerima yang dibatalkan) | Klik ranjang dibatalkan |
| 3 | `@WrapMethod` pada `ServerPlayer#startSleepInBed` | Mixin mod lain, listener yang berjalan setelah mod ini |
| 3 | `@WrapMethod` pada `BedBlock#useWithoutItem` | Mixin yang menelan klik ranjang |
| 3 | `@ModifyReturnValue` pada `EventHooks#canEntityContinueSleeping` | Pemain dibangunkan paksa lewat event |
| 3 | `@WrapMethod` pada `ServerPlayer#stopSleepInBed` (opsional) | Mod yang langsung membangunkan pemain |

Saat sebuah penolakan dibatalkan, aturan vanilla (jarak, ruang di atas ranjang, siang/malam, monster,
dimensi) dicek ulang secara mandiri. Kalau vanilla juga menolak, penolakan tetap berlaku.

## Konfigurasi: `config/universal_sleep_override.toml`

| Opsi | Default | Arti |
|---|---|---|
| `enableSleepOverride` | true | Saklar utama |
| `bypassModSleepRestrictions` | true | Abaikan larangan dari mod |
| `bypassVanillaSleepRestrictions` | false | Abaikan juga pemeriksaan vanilla pilihan |
| `ignoreDaytimeCheck`, `ignoreMonsterCheck`, `ignoreDistanceCheck`, `ignoreObstructionCheck` | true | Hanya berlaku jika opsi di atas true |
| `ignoreDimensionCheck` | false | Sama; ranjang tetap meledak di Nether/End |
| `bypassBedInteractionBlock` | true | Pulihkan klik ranjang yang diblokir |
| `blockModForcedWakeUp` | false | Tolak mod yang membangunkan paksa di malam hari |
| `enableCompatibilityDetection` | true | Catat sumber penolakan |
| `notifyPlayer` | true | Pesan di action bar |
| `enableDebugLog` | false | Log detail |

## Keterbatasan

- Tidak ada override yang benar-benar universal. Ini tidak tertangani:
  - mod yang membungkus `startSleepInBed` di luar pembungkus mod ini dan tidak memanggil aslinya;
  - ranjang/kantong tidur buatan mod dengan sistem tidur sendiri (tanpa `startSleepInBed`);
  - mod yang memanggil `stopSleeping()` langsung, atau menghapus/mengganti blok ranjang;
  - mod yang hanya mencegah malam terlewati (pemain tetap bisa berbaring, malam tidak berganti);
  - klik ranjang yang ditelan pada ranjang modded yang meng-override `useWithoutItem`.
- Mod klaim/proteksi lahan yang memblokir klik ranjang juga akan dilewati. Set
  `bypassBedInteractionBlock = false` jika tidak diinginkan.
- Sumber penolakan hanya pasti teridentifikasi untuk `CanPlayerSleepEvent`. Untuk mixin, log hanya
  menampilkan *tersangka* berdasarkan nama.
- Efek samping mod lain (pesan, efek, biaya) yang terjadi saat menolak tidak dibatalkan.

## Hasil pengujian

Sesi pembuatan tidak bisa mengakses server NeoForge dan Mojang, sehingga:

| Pemeriksaan | Status |
|---|---|
| Logika keputusan (`SleepPolicy`) | Lulus, dijalankan dengan JDK 21 tanpa JUnit |
| Sintaks Java | Tidak ada error sintaks |
| Kompilasi terhadap Minecraft/NeoForge | **Belum** |
| GameTest di server | **Belum** |
| Main manual (client, multiplayer, bersama modpack) | **Belum** |

API event, hook, dan field yang dipatch NeoForge dicocokkan dengan source NeoForge branch `1.21.1`.
Sebagian nama method vanilla (misalnya `useWithoutItem`, `canSetSpawn`, `isPreventingPlayerRest`) dan
API event bus tidak ada di source itu, jadi baru terbukti benar setelah kompilasi.

### GameTest yang disediakan

Tidur dan bangun normal; siang tetap ditolak; larangan lewat event (prioritas HIGH dan LOWEST);
pembangunan paksa saat tidur; klik ranjang dibatalkan. Listener di dalam tes berperan sebagai "mod lain".

### Checklist manual

1. Tanpa mod lain: tidur, malam terlewati, bangun normal, tombol "Leave Bed" berfungsi.
2. Mode survival dengan zombie di dekat ranjang: tetap ditolak.
3. Siang hari: tetap ditolak.
4. Dengan mod pelarang tidur / modpack-mu: tidur berhasil, cek log `[UniversalSleepOverride]`.
5. Server dengan dua pemain: hitungan pemain tidur benar.
