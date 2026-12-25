using System.Collections;
using UnityEngine;
using ZombieSurvival3D.Core;

namespace ZombieSurvival3D.Gameplay
{
    public class WeaponController : MonoBehaviour
    {
        public WeaponSpecData activeWeapon;
        public int ammoInMag = 15;
        public int ammoReserve = 90;
        public bool isReloading;
        public Transform weaponSocket;
        public AudioManager audioManager;
        public ParticleSystem muzzleFlashFx;
        public StageSpawner stageSpawner;
        public ShelterSystem shelter;
        public ShopAndInventorySystem shop;

        private float _fireCooldown;
        private ProceduralRigAnimator _rig;

        private void Awake()
        {
            _rig = GetComponent<ProceduralRigAnimator>();
            if (activeWeapon == null) activeWeapon = WeaponCatalog.BuildAll50()[0];
            if (weaponSocket == null)
            {
                foreach (Transform t in GetComponentsInChildren<Transform>())
                    if (t.name == "Arm_R") { weaponSocket = t; break; }
            }
            if (stageSpawner == null) stageSpawner = FindObjectOfType<StageSpawner>();
            if (shelter == null) shelter = FindObjectOfType<ShelterSystem>();
            if (shop == null) shop = FindObjectOfType<ShopAndInventorySystem>();
        }

        private void Update()
        {
            _fireCooldown = Mathf.Max(0f, _fireCooldown - Time.deltaTime);
            if ((Input.GetKeyDown(KeyCode.R) || MobileInputState.ReloadQueued) && !isReloading)
            {
                MobileInputState.ReloadQueued = false;
                StartCoroutine(ReloadRoutine());
            }
            if ((Input.GetMouseButton(0) || MobileInputState.Firing) && _fireCooldown <= 0f && !isReloading)
                Fire();
        }

        public void EquipWeaponModel(GameObject weaponPrefab)
        {
            if (weaponSocket == null || weaponPrefab == null) return;
            foreach (Transform child in weaponSocket)
                if (child.name.StartsWith("EquippedWeapon_")) Destroy(child.gameObject);
            var wGo = Instantiate(weaponPrefab, weaponSocket);
            wGo.name = "EquippedWeapon_" + weaponPrefab.name;
            wGo.transform.localPosition = new Vector3(0.02f, -0.34f, 0.20f);
            wGo.transform.localRotation = Quaternion.identity;
        }

        private float ComputeDamage()
        {
            float baseDmg = activeWeapon != null ? activeWeapon.baseDamage : 28f;
            float shelterMult = shelter != null ? shelter.GetArmoryDamageMultiplier() : 1f;
            float upgradeMult = 1f;
            if (shop != null && shop.Profile != null && activeWeapon != null)
            {
                var up = shop.Profile.weaponUpgrades.Find(u => u.weaponId == activeWeapon.id);
                if (up != null) upgradeMult += (up.damageLevel - 1) * 0.14f;
            }
            return baseDmg * shelterMult * upgradeMult;
        }

        public void Fire()
        {
            if (ammoInMag <= 0) { StartCoroutine(ReloadRoutine()); return; }
            ammoInMag--;
            _fireCooldown = 1f / Mathf.Max(0.5f, activeWeapon.fireRate);
            if (_rig != null) _rig.TriggerFireRecoil();
            if (muzzleFlashFx != null) muzzleFlashFx.Play();
            if (audioManager != null) audioManager.PlayGunshot();
            if (stageSpawner != null) stageSpawner.AlertNearbyZombies(transform.position, 1.35f);

            Camera cam = Camera.main;
            if (cam != null && Physics.Raycast(cam.transform.position, cam.transform.forward, out RaycastHit hit, activeWeapon.range))
            {
                var z = hit.collider.GetComponentInParent<ZombieAI>();
                if (z != null) z.TakeDamage(ComputeDamage());
            }
        }

        private IEnumerator ReloadRoutine()
        {
            if (ammoReserve <= 0 || ammoInMag >= activeWeapon.magSize) yield break;
            isReloading = true;
            if (audioManager != null) audioManager.PlayReload();
            yield return new WaitForSeconds(activeWeapon.reloadSeconds);
            int need = activeWeapon.magSize - ammoInMag;
            int take = Mathf.Min(need, ammoReserve);
            ammoInMag += take;
            ammoReserve -= take;
            isReloading = false;
        }
    }
}
