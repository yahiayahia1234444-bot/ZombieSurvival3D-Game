using System;
using UnityEngine;
using ZombieSurvival3D.Core;

namespace ZombieSurvival3D.Gameplay
{
    public class ShopAndInventorySystem : MonoBehaviour
    {
        public PlayerSaveProfile Profile { get; private set; }
        public GameServerWebSocketClient ServerClient;

        public event Action<string> OnPurchaseConfirmed;

        private void Awake()
        {
            Profile = InventorySaveStore.Load("offline_local");
            LocalizationSystem.SetLanguage(Profile.languageCode);
        }

        public bool BuyWeapon(WeaponSpecData w)
        {
            if (w == null || Profile.ownedWeapons.Contains(w.id)) return false;
            if (Profile.cash < w.priceCash) return false;
            string txId = Guid.NewGuid().ToString("N");
            if (!InventorySaveStore.TryRegisterTx(Profile, txId)) return false;
            Profile.cash -= w.priceCash;
            Profile.ownedWeapons.Add(w.id);
            Profile.equippedWeapon = w.id;
            InventorySaveStore.SaveAtomic(Profile);
            if (ServerClient != null && ServerClient.IsConnected) _ = ServerClient.BuyWeaponAsync(w.id, txId);
            OnPurchaseConfirmed?.Invoke(w.id);
            return true;
        }

        public bool UpgradeWeaponStat(string weaponId, string stat, int cashCost)
        {
            if (!Profile.ownedWeapons.Contains(weaponId) || Profile.cash < cashCost) return false;
            var entry = Profile.weaponUpgrades.Find(u => u.weaponId == weaponId);
            if (entry == null)
            {
                entry = new WeaponUpgradeEntry { weaponId = weaponId };
                Profile.weaponUpgrades.Add(entry);
            }
            switch (stat)
            {
                case "damage": if (entry.damageLevel >= 5) return false; entry.damageLevel++; break;
                case "fireRate": if (entry.fireRateLevel >= 5) return false; entry.fireRateLevel++; break;
                case "magSize": if (entry.magSizeLevel >= 5) return false; entry.magSizeLevel++; break;
                case "reload": if (entry.reloadLevel >= 5) return false; entry.reloadLevel++; break;
                default: return false;
            }
            Profile.cash -= cashCost;
            InventorySaveStore.SaveAtomic(Profile);
            return true;
        }

        public bool BuyEquipment(EquipmentSpecData eq)
        {
            if (eq == null || Profile.ownedEquipment.Contains(eq.id) || Profile.cash < eq.priceCash) return false;
            string txId = Guid.NewGuid().ToString("N");
            if (!InventorySaveStore.TryRegisterTx(Profile, txId)) return false;
            Profile.cash -= eq.priceCash;
            Profile.ownedEquipment.Add(eq.id);
            if (eq.slot == "helmet") Profile.equippedHelmet = eq.id;
            else if (eq.slot == "armor") Profile.equippedArmor = eq.id;
            else Profile.equippedUtility = eq.id;
            InventorySaveStore.SaveAtomic(Profile);
            OnPurchaseConfirmed?.Invoke(eq.id);
            return true;
        }

        public bool CraftMedkit()
        {
            if (Profile.herbs < 2) return false;
            Profile.herbs -= 2;
            Profile.medkits += 1;
            InventorySaveStore.SaveAtomic(Profile);
            return true;
        }

        public bool CraftAmmo(string weaponId, int amount = 30)
        {
            if (Profile.scrap < 2 || Profile.gunpowder < 2) return false;
            Profile.scrap -= 2;
            Profile.gunpowder -= 2;
            var entry = Profile.ammoReserve.Find(a => a.weaponId == weaponId);
            if (entry == null) { entry = new AmmoEntry { weaponId = weaponId, count = 0 }; Profile.ammoReserve.Add(entry); }
            entry.count += amount;
            InventorySaveStore.SaveAtomic(Profile);
            return true;
        }

        public bool CraftGrenade()
        {
            if (Profile.scrap < 3 || Profile.gunpowder < 3) return false;
            Profile.scrap -= 3;
            Profile.gunpowder -= 3;
            Profile.grenades += 1;
            InventorySaveStore.SaveAtomic(Profile);
            return true;
        }

        public bool CraftFoodRation()
        {
            if (Profile.herbs < 1 || Profile.cash < 15) return false;
            Profile.herbs -= 1;
            Profile.cash -= 15;
            Profile.foodRations += 1;
            InventorySaveStore.SaveAtomic(Profile);
            return true;
        }

        public void SyncWithServer()
        {
            if (ServerClient != null && ServerClient.IsConnected)
            {
                _ = ServerClient.SyncProfileAsync(Profile.playerId, Profile.cash, Profile.gems, Profile.highestStage);
            }
        }
    }
}
