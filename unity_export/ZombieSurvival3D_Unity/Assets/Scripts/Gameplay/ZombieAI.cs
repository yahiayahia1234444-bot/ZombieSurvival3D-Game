using UnityEngine;
using ZombieSurvival3D.Core;

namespace ZombieSurvival3D.Gameplay
{
    public class ZombieAI : MonoBehaviour
    {
        public ZombieArchetype archetype = ZombieArchetype.Walker;
        public float maxHp = 100f;
        public float currentHp = 100f;
        public float moveSpeed = 3.2f;
        public float attackRange = 2.0f;
        public float attackDamage = 12f;
        public Transform targetPlayer;

        private void Update()
        {
            if (targetPlayer == null || currentHp <= 0f) return;
            Vector3 toTarget = targetPlayer.position - transform.position;
            toTarget.y = 0f;
            float dist = toTarget.magnitude;
            if (dist > attackRange)
            {
                transform.position += toTarget.normalized * (moveSpeed * Time.deltaTime);
                transform.rotation = Quaternion.LookRotation(toTarget);
            }
        }

        public void TakeDamage(float dmg)
        {
            currentHp -= dmg;
            if (currentHp <= 0f) Destroy(gameObject, 0.5f);
        }
    }
}
