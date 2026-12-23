# إعداد Meta Facebook Login — Zombie Survival 3D

هذه القائمة تحتوي على القيم **الفعلية المستخرجة من المشروع** (بدون أي مفاتيح سرّية أو وهمية).

## 1. القيم الجاهزة للإدخال في Meta for Developers
| الحقل | القيمة الفعلية |
| --- | --- |
| Package Name | `com.aistudio.zombiesurvival3d.kqzmpw` |
| Class Name / Main Activity | `com.example.MainActivity` |
| Debug Key Hash (من `debug.keystore`) | `w4Lp3ISFojXibQYPLY0dYd2tAlE=` |
| Debug SHA-1 | `C3:82:E9:DC:84:85:A2:35:E2:6D:06:0F:2D:8D:1D:61:DD:AD:02:51` |
| Debug SHA-256 | `E4:43:E9:FE:E4:19:13:12:0C:34:95:71:AC:62:38:56:BE:2F:AF:71:C0:BB:54:EC:AD:E9:1F:67:C6:A6:C5:A6` |
| Firebase Project ID | `gen-lang-client-0983327498` |
| Valid OAuth Redirect URI | `https://gen-lang-client-0983327498.firebaseapp.com/__/auth/handler` |
| Privacy Policy URL (بعد نشر آخر تحديث على Render) | `https://zombie-survival-3d-server.onrender.com/privacy-policy` |
| Data Deletion URL (بعد نشر آخر تحديث على Render) | `https://zombie-survival-3d-server.onrender.com/data-deletion` |
| Server Facebook Status Endpoint | `https://zombie-survival-3d-server.onrender.com/auth/facebook/status` |

> ملاحظة: عند إنشاء مفتاح Release رسمي (`my-upload-key.jks`)، احسب Key Hash الخاص به وأضفه أيضاً في Meta بجانب Debug Key Hash:
> ```bash
> keytool -exportcert -alias upload -keystore my-upload-key.jks | openssl sha1 -binary | openssl base64
> ```

## 2. الخطوات المطلوبة من حسابك في Meta وFirebase وRender
1. **Meta for Developers** (`https://developers.facebook.com/apps`):
   - أنشئ تطبيقاً من نوع **Consumer / Authenticate and request data from users**.
   - أضف منتج **Facebook Login**.
   - من **Settings → Basic** انسخ:
     - **App ID**
     - **App Secret** (سرّي — لا تضعه أبداً في Android أو GitHub!)
   - من **Settings → Advanced → Security** انسخ **Client Token**.
   - من **Facebook Login → Settings** أضف في **Valid OAuth Redirect URIs**:
     `https://gen-lang-client-0983327498.firebaseapp.com/__/auth/handler`
   - أضف منصة **Android** وأدخل القيم من الجدول أعلاه (`Package Name`، `Class Name`، `Key Hash`).
   - في **Settings → Basic** ضع رابط سياسة الخصوصية وحذف البيانات أعلاه.

2. **Firebase Console** (`gen-lang-client-0983327498`):
   - اذهب إلى **Authentication → Sign-in method → Facebook → Enable**.
   - أدخل **App ID** و**App Secret** واحفظ.

3. **Render Dashboard** (خدمة `zombie-survival-3d-server`):
   - اذهب إلى **Environment** وأضف المتغيرين السريين:
     - `FACEBOOK_APP_ID` = قيمة Meta App ID
     - `FACEBOOK_APP_SECRET` = قيمة Meta App Secret
   - أعد النشر (Redeploy) ثم افتح:
     `https://zombie-survival-3d-server.onrender.com/auth/facebook/status`
     يجب أن يعود **`"configured": true`** ويختفي `FB_NOT_CONFIGURED`.

4. **ملف Android `app/src/main/res/values/strings.xml` (قيم عامة فقط بدون App Secret!):**
   ```xml
   <string name="facebook_app_id" translatable="false">YOUR_REAL_APP_ID</string>
   <string name="facebook_client_token" translatable="false">YOUR_REAL_CLIENT_TOKEN</string>
   <string name="fb_login_protocol_scheme" translatable="false">fbYOUR_REAL_APP_ID</string>
   ```
   ثم أعد بناء APK.
