# Zombie Survival 3D

لعبة بقاء ثلاثية الأبعاد (Kotlin + Jetpack Compose + OpenGL ES 2.0 + Firebase + Node.js WebSocket Server).

A native Android 3D open-world zombie survival shooter built with Kotlin, Jetpack Compose, custom OpenGL ES 2.0 rendering, Firebase Auth/Firestore, and an optional self-hosted authoritative Node.js WebSocket multiplayer server.

---

## المميزات / Features

- **30 منطقة ثلاثية الأبعاد متصلة (6×5)** مع طقس ديناميكي (مطر، ثلج، عواصف رملية، ضباب، أبواغ، رماد) ودورة ليل/نهار.
  - 30 interconnected 3D open-world zones with dynamic weather and a gentle day/night lighting cycle.
- **6 شخصيات ثلاثية الأبعاد قابلة للعب** بما فيها **نوفا فانغارد (`CYBER_VANGUARD`)** بدرع مستقبلي مضاء.
  - 6 playable 3D character presets including the original armored sci-fi hero `CYBER_VANGUARD`.
- **10 أنواع زومبي** منها المدرّع (`ARMORED`)، المتحوّل السريع (`MUTANT`)، والرامي بحمض (`RANGED`)، بالإضافة للزعماء.
  - 10 zombie archetypes including `ARMORED` (35% body damage reduction, full headshot damage), `MUTANT`, `RANGED` (acid spit projectiles), and stage bosses.
- **10 أسلحة قابلة للشراء والتطوير** مع شريط اختيار سريع وأيقونات بأسلوب Free Fire.
  - 10 weapons with 4 upgradeable stats (Power, Fire Rate, Magazine, Reload Speed) and a compact bottom weapon bar.
- **40 مرحلة** مع زعماء في المراحل 5، 10، 15، 20، 25، 30، 35، 40 وقاعدة 0 مكافآت عند إعادة المرحلة المنتهية.
  - 40 stages with bosses every 5th stage and zero extra rewards on replay.
- **تحكم هاتفي متكامل** وقائمة إيقاف مؤقت تتضمن إعدادات الصوت، جودة الرسومات، وضع الأداء، وحساسية الكاميرا.
  - Mobile TPS controls and an upgraded Pause Menu with live audio, graphics tier, performance mode, and sensitivity controls.
- **أونلاين حقيقي بطريقتين**:
  - **Firebase Firestore Real-Time** (مفعّل افتراضياً).
  - **خادم Node.js WebSocket مستقل (`server/`)** يدعم المناطق، أكواد الدعوة، أكواد الأصدقاء، مزامنة الزومبي، حماية الغش، وفترة سماح إعادة الاتصال (20 ثانية).

---

## بناء تطبيق أندرويد / Android Build

```bash
./gradlew :app:testDebugUnitTest --no-daemon
./gradlew :app:assembleDebug --no-daemon
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`.

---

## تشغيل ونشر الخادم / Multiplayer Server (`server/`)

### Local Run & Tests
```bash
cd server
cp .env.example .env
npm install
npm test
npm start
```

### Deploy Options (included in `server/`)
- **Render**: Use `server/render.yaml` (Docker blueprint, auto-generates `SESSION_SECRET`).
- **Fly.io**: `cd server && fly launch --copy-config && fly secrets set SESSION_SECRET=$(openssl rand -hex 32) && fly deploy`.
- **Docker**:
  ```bash
  cd server
  docker build -t zombie-survival-3d-server .
  docker run -p 8090:8090 -e SESSION_SECRET=$(openssl rand -hex 32) zombie-survival-3d-server
  ```

After deploying, open the **Online** tab inside the app and enter your `wss://your-server-domain` URL (or set `GAME_SERVER_URL` in your environment).

---

## النسخ الاحتياطي عبر GitHub / GitHub Sync

Use the **GitHub** integration button in AI Studio to connect and push this repository as `ZombieSurvival3D`.
Never commit `.env`, `google-services.json`, keystores (`*.keystore`), or built archives (`*.apk`, `*.zip`).
