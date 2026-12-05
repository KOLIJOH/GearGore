# GearGore

Android-приложение для учета заявок на ремонт оборудования в учебных кабинетах.

## Сборка

Нужны JDK 17 и Android SDK 35 (minSdk 26).

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew assembleRelease
```

Для релизной сборки требуется `app/release.keystore`.