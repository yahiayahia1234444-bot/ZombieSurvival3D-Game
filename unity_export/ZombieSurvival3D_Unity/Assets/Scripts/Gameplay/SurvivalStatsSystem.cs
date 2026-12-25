using UnityEngine;
using ZombieSurvival3D.Core;

namespace ZombieSurvival3D.Gameplay
{
    /// <summary>
    /// Interconnected survival vitals: Health regen, Stamina, Energy, Hunger, and Thirst.
    /// Synchronizes directly with PlayerSaveProfile and Shelter MedBay/Generator levels.
    /// </summary>
    public class SurvivalStatsSystem : MonoBehaviour
    {
        public PlayerController player;
        public ShopAndInventorySystem shop;
        public ShelterSystem shelter;

        public float maxStamina = 100f;
        public float currentStamina = 100f;
        public float maxEnergy = 100f;
        public float currentEnergy = 100f;
        public float hunger = 100f;
        public float thirst = 100f;

        [Header("Drain / Regen Rates (per second)")]
        public float hungerDrainPerSec = 0.09f;
        public float thirstDrainPerSec = 0.14f;
        public float sprintStaminaDrain = 18f;
        public float staminaRegenRate = 14f;

        private float _syncTimer;

        private void Start()
        {
            if (shop != null && shop.Profile != null)
            {
                hunger = Mathf.Clamp(shop.Profile.hunger, 10f, 100f);
                thirst = Mathf.Clamp(shop.Profile.thirst, 10f, 100f);
                currentEnergy = Mathf.Clamp(shop.Profile.energy, 10f, maxEnergy);
                currentStamina = Mathf.Clamp(shop.Profile.stamina, 10f, maxStamina);
            }
        }

        private void Update()
        {
            float dt = Time.deltaTime;
            float genBonus = shelter != null ? 1f + (shelter.generatorLevel - 1) * 0.1f : 1f;
            float medBonus = shelter != null ? (shelter.medBayLevel - 1) * 0.4f : 0f;

            hunger = Mathf.Max(0f, hunger - hungerDrainPerSec * dt);
            thirst = Mathf.Max(0f, thirst - thirstDrainPerSec * dt);

            bool fed = hunger > 25f && thirst > 25f;
            float targetEnergyCap = fed ? maxEnergy : maxEnergy * 0.55f;
            currentEnergy = Mathf.MoveTowards(currentEnergy, targetEnergyCap, dt * (fed ? 2.5f * genBonus : 1.5f));

            if (player != null)
            {
                if (player.isSprinting && player.isMoving)
                {
                    currentStamina = Mathf.Max(0f, currentStamina - sprintStaminaDrain * dt);
                }
                else
                {
                    float regen = staminaRegenRate * (fed ? 1f : 0.45f) * genBonus;
                    currentStamina = Mathf.Min(Mathf.Min(maxStamina, currentEnergy), currentStamina + regen * dt);
                }

                if (fed && player.currentHp > 0f && player.currentHp < player.maxHp && medBonus > 0f)
                {
                    player.Heal(medBonus * dt);
                }
                else if ((hunger <= 0.1f || thirst <= 0.1f) && player.currentHp > 15f)
                {
                    player.ApplyDamage(0.8f * dt);
                }
            }

            _syncTimer += dt;
            if (_syncTimer >= 5f)
            {
                _syncTimer = 0f;
                FlushToProfile();
            }
        }

        public bool CanSprint() => currentStamina > 6f;

        public bool UseMedkit()
        {
            if (shop == null || shop.Profile == null || shop.Profile.medkits <= 0 || player == null) return false;
            shop.Profile.medkits--;
            float bonus = shelter != null ? 45f + (shelter.medBayLevel - 1) * 10f : 45f;
            player.Heal(bonus);
            InventorySaveStore.SaveAtomic(shop.Profile);
            return true;
        }

        public bool ConsumeFood()
        {
            if (shop == null || shop.Profile == null || shop.Profile.foodRations <= 0) return false;
            shop.Profile.foodRations--;
            hunger = Mathf.Min(100f, hunger + 38f);
            currentEnergy = Mathf.Min(maxEnergy, currentEnergy + 18f);
            FlushToProfile(true);
            return true;
        }

        public bool ConsumeWater()
        {
            if (shop == null || shop.Profile == null || shop.Profile.waterBottles <= 0) return false;
            shop.Profile.waterBottles--;
            thirst = Mathf.Min(100f, thirst + 44f);
            currentStamina = Mathf.Min(maxStamina, currentStamina + 25f);
            FlushToProfile(true);
            return true;
        }

        public void FlushToProfile(bool saveNow = false)
        {
            if (shop == null || shop.Profile == null) return;
            shop.Profile.hunger = hunger;
            shop.Profile.thirst = thirst;
            shop.Profile.energy = currentEnergy;
            shop.Profile.stamina = currentStamina;
            if (saveNow) InventorySaveStore.SaveAtomic(shop.Profile);
        }
    }
}
