using System;
using UnityEngine;
using UnityEngine.AI;
using ZombieSurvival3D.Core;

namespace ZombieSurvival3D.Gameplay
{
    public enum ZombieAiState { Idle, Patrol, Alerted, Chase, Attack, Dead }

    /// <summary>
    /// AAA-structured Zombie AI with NavMesh pathfinding (+ raycast obstacle avoidance fallback),
    /// sight cone and hearing detection, 13 archetype behaviors, distance-based mobile throttling,
    /// and zero-GC ObjectPoolManager recycling.
    /// </summary>
    public class ZombieAI : MonoBehaviour, IPoolable
    {
        public ZombieArchetype archetype = ZombieArchetype.NORMAL;
        public ZombieAiState state = ZombieAiState.Patrol;
        public float maxHp = 100f;
        public float currentHp = 100f;
        public float moveSpeed = 3.2f;
        public float attackRange = 2.1f;
        public float attackDamage = 12f;
        public float attackCooldown = 1.2f;
        public float sightRange = 24f;
        public float sightAngle = 115f;
        public float hearingRange = 18f;
        public float armorDamageReduction = 0f;
        public Transform targetPlayer;
        public ObjectPoolManager poolManager;
        public ParticleSystem nonGoryHitFx;

        public event Action<ZombieAI> OnZombieDefeated;

        private float _atkTimer;
        private float _thinkTimer;
        private float _patrolTimer;
        private Vector3 _patrolTarget;
        private bool _dead;
        private ProceduralRigAnimator _rig;
        private NavMeshAgent _agent;

        private void Awake()
        {
            _rig = GetComponent<ProceduralRigAnimator>();
            _agent = GetComponent<NavMeshAgent>();
            ApplyArchetypeTuning();
        }

        public void ApplyArchetypeTuning()
        {
            armorDamageReduction = 0f;
            attackRange = 2.1f;
            attackCooldown = 1.2f;
            switch (archetype)
            {
                case ZombieArchetype.FAST:
                case ZombieArchetype.HAZMAT_RUNNER:
                    moveSpeed *= 1.38f;
                    attackCooldown = 0.85f;
                    hearingRange = 24f;
                    break;
                case ZombieArchetype.ARMORED:
                    armorDamageReduction = 0.42f;
                    moveSpeed *= 0.88f;
                    break;
                case ZombieArchetype.RANGED:
                case ZombieArchetype.MUTANT:
                    attackRange = 9.5f;
                    attackCooldown = 2.1f;
                    break;
                case ZombieArchetype.EXPLOSIVE:
                    moveSpeed *= 1.15f;
                    attackRange = 2.6f;
                    attackDamage *= 1.9f;
                    break;
                case ZombieArchetype.GIANT:
                case ZombieArchetype.BOSS:
                case ZombieArchetype.COLOSSUS_BOSS:
                    armorDamageReduction = 0.25f;
                    attackRange = 3.2f;
                    attackDamage *= 1.75f;
                    sightRange = 36f;
                    hearingRange = 34f;
                    break;
            }
        }

        public void OnSpawnFromPool()
        {
            _dead = false;
            currentHp = maxHp;
            state = ZombieAiState.Chase;
            _atkTimer = 0f;
            _thinkTimer = UnityEngine.Random.Range(0f, 0.15f);
            if (_agent != null && _agent.isOnNavMesh) _agent.isStopped = false;
        }

        public void OnReturnToPool()
        {
            if (_agent != null && _agent.isOnNavMesh) _agent.isStopped = true;
            OnZombieDefeated = null;
        }

        public void AlertBySound(Vector3 soundOrigin, float loudness)
        {
            if (_dead) return;
            float sqr = (soundOrigin - transform.position).sqrMagnitude;
            float r = hearingRange * Mathf.Max(0.5f, loudness);
            if (sqr <= r * r) state = ZombieAiState.Chase;
        }

        private void Update()
        {
            if (_dead) return;
            float dt = Time.deltaTime;
            _atkTimer = Mathf.Max(0f, _atkTimer - dt);

            if (targetPlayer == null) return;

            Vector3 toTarget = targetPlayer.position - transform.position;
            toTarget.y = 0f;
            float dist = toTarget.magnitude;

            // Distance-based AI throttling for smooth mobile performance with large hordes
            _thinkTimer -= dt;
            if (_thinkTimer <= 0f)
            {
                _thinkTimer = dist > 28f ? 0.35f : (dist > 14f ? 0.16f : 0.05f);
                EvaluatePerception(toTarget, dist);
            }

            if (state == ZombieAiState.Chase && dist > attackRange)
            {
                MoveToward(targetPlayer.position, dt, moveSpeed);
                if (_rig != null) _rig.UpdateMotion(1f, false, false);
            }
            else if (state == ZombieAiState.Patrol)
            {
                _patrolTimer -= dt;
                if (_patrolTimer <= 0f)
                {
                    _patrolTimer = UnityEngine.Random.Range(2.5f, 5.5f);
                    Vector2 rnd = UnityEngine.Random.insideUnitCircle * 8f;
                    _patrolTarget = transform.position + new Vector3(rnd.x, 0f, rnd.y);
                }
                MoveToward(_patrolTarget, dt, moveSpeed * 0.4f);
                if (_rig != null) _rig.UpdateMotion(0.35f, false, false);
            }
            else if (dist <= attackRange && _atkTimer <= 0f)
            {
                state = ZombieAiState.Attack;
                _atkTimer = attackCooldown;
                if (_rig != null) _rig.TriggerAttack();
                PerformAttack();
            }
        }

        private void EvaluatePerception(Vector3 toTarget, float dist)
        {
            if (dist <= hearingRange * 0.55f)
            {
                state = ZombieAiState.Chase;
                return;
            }
            if (dist <= sightRange)
            {
                float angle = Vector3.Angle(transform.forward, toTarget.normalized);
                if (angle <= sightAngle * 0.5f)
                {
                    state = ZombieAiState.Chase;
                    return;
                }
            }
            if (state == ZombieAiState.Attack && dist > attackRange * 1.25f)
            {
                state = ZombieAiState.Chase;
            }
            else if (dist > sightRange * 1.6f)
            {
                state = ZombieAiState.Patrol;
            }
        }

        private void MoveToward(Vector3 destination, float dt, float speed)
        {
            if (_agent != null && _agent.enabled && _agent.isOnNavMesh)
            {
                _agent.speed = speed;
                _agent.SetDestination(destination);
                return;
            }

            // Fallback steering with raycast obstacle avoidance when NavMesh is not yet baked
            Vector3 dir = destination - transform.position;
            dir.y = 0f;
            if (dir.sqrMagnitude < 0.04f) return;
            dir.Normalize();

            if (Physics.Raycast(transform.position + Vector3.up * 0.8f, dir, 1.6f))
            {
                Vector3 side = Vector3.Cross(Vector3.up, dir);
                dir = Physics.Raycast(transform.position + Vector3.up * 0.8f, side, 1.6f) ? -side : side;
            }

            transform.position += dir * (speed * dt);
            transform.rotation = Quaternion.Slerp(transform.rotation, Quaternion.LookRotation(dir), dt * 8f);
        }

        private void PerformAttack()
        {
            var player = targetPlayer.GetComponent<PlayerController>();
            if (player != null) player.ApplyDamage(attackDamage);

            if (archetype == ZombieArchetype.EXPLOSIVE)
            {
                if (nonGoryHitFx != null) nonGoryHitFx.Play();
                Die();
            }
        }

        public void TakeDamage(float dmg)
        {
            if (_dead) return;
            float effective = dmg * (1f - Mathf.Clamp01(armorDamageReduction));
            currentHp -= effective;
            state = ZombieAiState.Chase;
            if (nonGoryHitFx != null) nonGoryHitFx.Play();
            if (currentHp <= 0f) Die();
        }

        private void Die()
        {
            if (_dead) return;
            _dead = true;
            state = ZombieAiState.Dead;
            if (_agent != null && _agent.isOnNavMesh) _agent.isStopped = true;
            if (_rig != null) _rig.TriggerDeath();
            OnZombieDefeated?.Invoke(this);
            if (poolManager != null) Invoke(nameof(RecycleToPool), 1.4f);
            else Destroy(gameObject, 1.5f);
        }

        private void RecycleToPool()
        {
            if (poolManager != null) poolManager.Despawn(gameObject);
        }
    }
}
