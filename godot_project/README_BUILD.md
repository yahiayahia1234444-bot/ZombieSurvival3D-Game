# Zombie Survival 3D — Standalone Godot 4.3 Project

هذا مشروع **Godot 4.3 مستقل** يستخدم الأصول الحقيقية نفسها المأخوذة من مشروع Android الأصلي (21 نموذج `.glb` و 26 خامة PBR `.png`).
**ملاحظة مهمة:** بيئة البناء السحابية هنا لا تحتوي على محرر `Godot 4.3` أو `Wine` أو `MinGW`، لذا لم يتم تصدير ملف `.exe` أو `ZombieSurvival3D_Android.apk` (نسخة Godot) داخل الحاوية — يجب فتح المشروع في **Godot 4.3** وتصديره بالأوامر أدناه.

## التصدير إلى Windows 10/11 (EXE)
1. ثبّت **Godot 4.3** + **Export Templates** (`Editor -> Manage Export Templates`).
2. افتح `project.godot`.
3. اضغط `Project -> Export -> Windows Desktop -> Export Project` أو شغّل:
```bash
godot4 --headless --export-release "Windows Desktop" "../ZombieSurvival3D_Windows/ZombieSurvival3D.exe"
```

## التصدير إلى Android (APK من Godot)
1. اضبط مسار Android SDK و Java في `Editor -> Editor Settings -> Export -> Android`.
2. اضغط `Project -> Export -> Android -> Export Project` أو شغّل:
```bash
godot4 --headless --export-release "Android" "../ZombieSurvival3D_Android.apk"
```

## التحكم
- **Windows:** `WASD` حركة، `Shift` ركض، `Space` قفز، `زر الفأرة الأيمن` تدوير الكاميرا، `زر الفأرة الأيسر` إطلاق النار، `R` إعادة تلقيم، `B` الحقيبة، `F11` ملء الشاشة.
- **Android:** دعم اللمس لتدوير الكاميرا وتحريك الشخصية.

## ما تم نقله
- النماذج ثلاثية الأبعاد (`.glb`) وخامات PBR (`.png`).
- `GameState.gd` (الحفظ المحلي الاحتياطي، Player ID، الأسلحة، الحقيبة، الاقتصاد).
- `TutorialManager.gd` (مراحل التدريب الـ 7 + مكافأة `+500$ / +10 جواهر` مرة واحدة فقط + إعادة بدون مكافأة).
- `AiGuideEngine.gd` (مساعد ذكي محلي بدون إنترنت بالعربية والإنجليزية).
- `GraphicsSettings.gd` (`Low / Medium / High / Ultra / Auto` مع SSAO و SSR و Volumetric Fog و Glow و MSAA).
- `NetworkClient.gd` (WebSocket جاهز للربط مع `server/index.js` عبر `set_server_url()`).
- **ملاحظة:** مصادقة Firebase/Google/Facebook/Apple الأصلية تحتاج إضافات خارجية داخل Godot أو ربطها عبر الخادم.
