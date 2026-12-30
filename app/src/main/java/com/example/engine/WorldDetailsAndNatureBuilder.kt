package com.example.engine

import com.example.game.model.BiomeFamily
import com.example.game.model.GraphicsTier
import com.example.game.model.ZoneId
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class WorldDetailMeshes(
    val zone: ZoneId,
    val tier: GraphicsTier,
    val roadDetails: SimpleMesh,
    val concreteProps: SimpleMesh,
    val metalProps: SimpleMesh,
    val barkProps: SimpleMesh,
    val foliageSway: SimpleMesh,
    val desertProps: SimpleMesh,
    val emissiveLamps: SimpleMesh,
    val mountainRing: SimpleMesh,
    val lampPositions: List<FloatArray>,
    val extraObstacles: List<AabbObstacle>
)

/**
 * High-detail procedural world dressing builder adding:
 * - Cracked roads, zebra crosswalks, curbs, manholes, storm drains, traffic signals & streetlamps
 * - Distant sculpted mountain ridges & valleys encircling each zone
 * - Multi-layered varied rocks (cracked, mossy, desert sandstone)
 * - Swaying trees, pines, palms, bushes, tall grass tufts & ribbed desert cacti
 * - Wind-rippled desert sand dunes & abandoned camp props
 * - Detailed abandoned vehicles (sedan, SUV/truck, yellow city bus) with windows, seats & wheels
 */
object WorldDetailsAndNatureBuilder {

    private val cache = mutableMapOf<ZoneId, WorldDetailMeshes>()

    fun getOrCreate(zone: ZoneId, tier: GraphicsTier): WorldDetailMeshes {
        val existing = cache[zone]
        if (existing != null && existing.tier == tier) return existing
        val built = buildForZone(zone, tier)
        cache[zone] = built
        return built
    }

    fun buildForZone(zone: ZoneId, tier: GraphicsTier): WorldDetailMeshes {
        val road = MeshBuilder(4096)
        val concrete = MeshBuilder(4096)
        val metal = MeshBuilder(6144)
        val bark = MeshBuilder(4096)
        val foliage = MeshBuilder(6144)
        val desert = MeshBuilder(4096)
        val emissive = MeshBuilder(1024)
        val mountains = MeshBuilder(4096)
        val lamps = mutableListOf<FloatArray>()
        val obstacles = mutableListOf<AabbObstacle>()

        val cx = zone.centerX
        val cz = zone.centerZ
        val isDesert = zone.biomeFamily == BiomeFamily.DESERT || zone.biomeFamily == BiomeFamily.COAST
        val isSnow = zone.biomeFamily == BiomeFamily.SNOW || zone.biomeFamily == BiomeFamily.MOUNTAIN
        val isUrban = zone.biomeFamily == BiomeFamily.CITY || zone.biomeFamily == BiomeFamily.HIGHWAY ||
            zone.biomeFamily == BiomeFamily.INDUSTRIAL || zone.biomeFamily == BiomeFamily.HOSPITAL ||
            zone.biomeFamily == BiomeFamily.MILITARY || zone.biomeFamily == BiomeFamily.RESTRICTED ||
            zone.biomeFamily == BiomeFamily.LAB

        // 1. Distant sculpted mountain ridges & valleys encircling the zone horizon
        buildMountainRing(mountains, cx, cz, zone, tier)

        // 2. Upgraded streets: curbs, crosswalks, lane markings, manholes, storm drains, streetlamps & traffic lights
        if (isUrban) {
            buildStreetDetails(road, concrete, metal, emissive, lamps, obstacles, cx, cz, tier)
        } else {
            // Rural / desert dirt edge markers & lanterns along trail
            for (s in listOf(-24f, -12f, 12f, 24f)) {
                val lx = cx + (if ((s.toInt() / 12) % 2 == 0) 6.5f else -6.5f)
                val lz = cz + s
                bark.addBox(lx, 1.8f, lz, 0.22f, 3.6f, 0.22f, 0.36f, 0.26f, 0.16f, 0.5f)
                emissive.addBox(lx, 3.68f, lz, 0.32f, 0.32f, 0.32f, 1.0f, 0.80f, 0.42f)
                lamps.add(floatArrayOf(lx, 3.6f, lz, 1.0f, 0.78f, 0.40f))
                obstacles.add(AabbObstacle.fromCenter(lx, lz, 0.42f, 0.42f, 3.8f))
            }
        }

        // 3. Detailed abandoned vehicles (Sedan, Pickup Truck, Yellow Bus) placed safely off spawn & buildings
        if (isUrban) {
            buildDetailedSedan(metal, concrete, cx - 10.2f, cz + 18f, 0.58f, 0.32f, 0.20f) // rusted brown-orange car
            obstacles.add(AabbObstacle.fromCenter(cx - 10.2f, cz + 18f, 2.3f, 4.6f))
            buildDetailedBus(metal, concrete, cx + 11.2f, cz + 22f) // iconic yellow school/city bus
            obstacles.add(AabbObstacle.fromCenter(cx + 11.2f, cz + 22f, 2.7f, 8.8f))
            buildDetailedPickup(metal, concrete, cx + 10.6f, cz - 28f, 0.30f, 0.36f, 0.42f)
            obstacles.add(AabbObstacle.fromCenter(cx + 10.6f, cz - 28f, 2.3f, 4.8f))
        } else if (isDesert) {
            buildDetailedPickup(metal, concrete, cx - 12f, cz + 19f, 0.62f, 0.44f, 0.28f)
            obstacles.add(AabbObstacle.fromCenter(cx - 12f, cz + 19f, 2.3f, 4.8f))
            buildDesertDunesAndCacti(desert, bark, foliage, obstacles, cx, cz, tier)
        } else {
            buildDetailedPickup(metal, concrete, cx + 13f, cz + 21f, 0.28f, 0.38f, 0.30f)
            obstacles.add(AabbObstacle.fromCenter(cx + 13f, cz + 21f, 2.3f, 4.8f))
        }

        // 4. Varied sculpted rocks (cracked/jagged/mossy/snow-dusted)
        val rockCount = if (tier == GraphicsTier.SMOOTH) 6 else if (tier == GraphicsTier.ULTRA) 14 else 10
        for (i in 0 until rockCount) {
            val angle = (i * 2.39996f) + (zone.ordinal * 0.7f)
            val dist = 34f + (i % 4) * 11f
            val rx = cx + cos(angle) * dist
            val rz = cz + sin(angle) * dist
            val scale = 1.2f + (i % 3) * 0.85f
            val (rr, rg, rb) = when {
                isDesert -> Triple(0.68f, 0.54f, 0.38f)
                isSnow -> Triple(0.62f, 0.66f, 0.72f)
                else -> Triple(0.42f, 0.44f, 0.41f)
            }
            addSculptedRockCluster(concrete, foliage, rx, rz, scale, rr, rg, rb, hasMoss = !isDesert && !isSnow)
            obstacles.add(AabbObstacle.fromCenter(rx + 0.2f * scale, rz, 2.1f * scale, 1.8f * scale, 1.65f * scale))
        }

        // 5. Swaying trees, bushes & tall grass clusters (placed in safe perimeter ring)
        val treeCount = when {
            isDesert -> 6
            tier == GraphicsTier.SMOOTH -> 8
            tier == GraphicsTier.ULTRA -> 22
            else -> 14
        }
        for (i in 0 until treeCount) {
            val angle = i * (PI.toFloat() * 2f / treeCount) + 0.35f + zone.ordinal * 0.21f
            val dist = 31f + (i % 3) * 12f
            val tx = cx + cos(angle) * dist
            val tz = cz + sin(angle) * dist
            val treeScale = 0.9f + (i % 3) * 0.30f
            if (isDesert) {
                val ds = 0.9f + (i % 3) * 0.28f
                addDeadDesertTree(bark, tx, tz, ds)
                obstacles.add(AabbObstacle.fromCenter(tx, tz, 0.75f * ds, 0.75f * ds, 3.8f * ds))
            } else {
                addDetailedTree(bark, foliage, tx, tz, treeScale, isPine = isSnow || i % 2 == 0, isSnow = isSnow)
                obstacles.add(AabbObstacle.fromCenter(tx, tz, 1.1f * treeScale, 1.1f * treeScale, 5.4f * treeScale))
            }
        }

        // Scattered grass/fern tufts for ground richness
        if (tier != GraphicsTier.SMOOTH && !isDesert) {
            val tuftCount = if (tier == GraphicsTier.ULTRA) 44 else 24
            for (i in 0 until tuftCount) {
                val a = (i * 1.618f) * 6.283f
                val d = 10f + (i % 8) * 5.5f
                val gx = cx + cos(a) * d
                val gz = cz + sin(a) * d
                val gr = if (isSnow) 0.66f else 0.20f + (i % 3) * 0.05f
                val gg = if (isSnow) 0.72f else 0.38f + (i % 4) * 0.05f
                val gb = if (isSnow) 0.74f else 0.16f + (i % 2) * 0.04f
                foliage.addBox(gx, 0.24f, gz, 0.18f, 0.48f, 0.10f, gr, gg, gb, 1.0f)
                foliage.addBox(gx + 0.14f, 0.20f, gz - 0.10f, 0.16f, 0.38f, 0.10f, gr * 0.9f, gg * 1.08f, gb * 0.9f, 1.0f)
            }
        }

        // Industrial shipping containers & fuel barrels for tactical cover silhouette
        if (isUrban) {
            addShippingContainer(metal, cx - 36f, cz + 26f, 0.22f, 0.36f, 0.54f)
            obstacles.add(AabbObstacle.fromCenter(cx - 36f, cz + 26f, 2.7f, 6.2f))
            addShippingContainer(metal, cx + 36f, cz + 30f, 0.64f, 0.26f, 0.22f)
            obstacles.add(AabbObstacle.fromCenter(cx + 36f, cz + 30f, 2.7f, 6.2f))
            addBarrelCluster(metal, cx - 14.5f, cz + 10.5f)
            obstacles.add(AabbObstacle.fromCenter(cx - 14.15f, cz + 10.9f, 1.6f, 1.6f, 1.1f))
            addBarrelCluster(metal, cx + 14.0f, cz - 8.5f)
            obstacles.add(AabbObstacle.fromCenter(cx + 14.35f, cz - 8.1f, 1.6f, 1.6f, 1.1f))
        }

        return WorldDetailMeshes(
            zone = zone,
            tier = tier,
            roadDetails = road.build(),
            concreteProps = concrete.build(),
            metalProps = metal.build(),
            barkProps = bark.build(),
            foliageSway = foliage.build(),
            desertProps = desert.build(),
            emissiveLamps = emissive.build(),
            mountainRing = mountains.build(),
            lampPositions = lamps,
            extraObstacles = obstacles
        )
    }

    private fun buildMountainRing(mb: MeshBuilder, cx: Float, cz: Float, zone: ZoneId, tier: GraphicsTier) {
        val peaks = if (tier == GraphicsTier.SMOOTH) 12 else 20
        val baseDist = 148f
        val (mr, mg, mbc) = when (zone.biomeFamily) {
            BiomeFamily.DESERT -> Triple(0.58f, 0.44f, 0.32f)
            BiomeFamily.SNOW, BiomeFamily.MOUNTAIN -> Triple(0.52f, 0.56f, 0.64f)
            BiomeFamily.FOREST, BiomeFamily.VILLAGE -> Triple(0.24f, 0.32f, 0.28f)
            else -> Triple(0.28f, 0.32f, 0.36f)
        }
        for (i in 0 until peaks) {
            val a = i * (PI.toFloat() * 2f / peaks) + (zone.ordinal * 0.14f)
            val d = baseDist + (i % 3) * 18f
            val px = cx + cos(a) * d
            val pz = cz + sin(a) * d
            val h = 24f + ((i * 37 + zone.ordinal * 13) % 28)
            val w = 24f + (i % 4) * 8f
            // Multi-tier sculpted craggy peak + optional snow cap
            mb.addTaperedCylinderY(px, -1f, pz, w, w * 0.22f, h, 6, mr, mg, mbc, 1.15f, 0.85f)
            if (zone.biomeFamily == BiomeFamily.SNOW || zone.biomeFamily == BiomeFamily.MOUNTAIN || h > 42f) {
                mb.addTaperedCylinderY(px, h * 0.68f, pz, w * 0.48f, w * 0.16f, h * 0.34f, 6, 0.86f, 0.90f, 0.96f, 1.1f, 0.9f)
            }
        }
    }

    private fun buildStreetDetails(
        road: MeshBuilder,
        concrete: MeshBuilder,
        metal: MeshBuilder,
        emissive: MeshBuilder,
        lamps: MutableList<FloatArray>,
        obstacles: MutableList<AabbObstacle>,
        cx: Float,
        cz: Float,
        tier: GraphicsTier
    ) {
        // Raised concrete sidewalks & curbs flanking the central avenue
        for (side in listOf(-1f, 1f)) {
            concrete.addBox(cx + side * 7.6f, 0.10f, cz, 2.2f, 0.20f, 76f, 0.56f, 0.56f, 0.54f, 0.35f)
            concrete.addBox(cx + side * 6.55f, 0.11f, cz, 0.22f, 0.22f, 76f, 0.68f, 0.66f, 0.60f, 0.35f)
        }
        // Zebra crosswalk stripes at z = cz + 12 and z = cz - 12
        for (cwZ in listOf(cz + 12f, cz - 12f)) {
            for (s in -5..5 step 2) {
                road.addBox(cx + s * 0.95f, 0.045f, cwZ, 0.56f, 0.02f, 3.2f, 0.88f, 0.88f, 0.84f, 0.5f)
            }
        }
        // Center dashed yellow lane dividers
        var dz = -34f
        while (dz <= 34f) {
            road.addBox(cx, 0.045f, cz + dz, 0.18f, 0.02f, 2.8f, 0.90f, 0.74f, 0.20f, 0.5f)
            dz += 6.4f
        }
        // Cracked asphalt dark patches & potholes
        road.addBox(cx - 2.4f, 0.032f, cz + 4.2f, 2.2f, 0.015f, 1.4f, 0.16f, 0.17f, 0.19f, 0.5f)
        road.addBox(cx + 3.1f, 0.032f, cz - 9.0f, 1.8f, 0.015f, 2.4f, 0.15f, 0.16f, 0.18f, 0.5f)
        // Circular iron manholes & curbside storm drains
        metal.addTaperedCylinderY(cx - 1.6f, 0.04f, cz + 8f, 0.48f, 0.48f, 0.03f, 8, 0.24f, 0.24f, 0.26f)
        metal.addTaperedCylinderY(cx + 2.2f, 0.04f, cz - 18f, 0.48f, 0.48f, 0.03f, 8, 0.24f, 0.24f, 0.26f)
        metal.addBox(cx - 6.1f, 0.045f, cz + 3f, 0.62f, 0.03f, 0.95f, 0.20f, 0.22f, 0.24f, 0.5f)
        metal.addBox(cx + 6.1f, 0.045f, cz - 6f, 0.62f, 0.03f, 0.95f, 0.20f, 0.22f, 0.24f, 0.5f)

        // Tall curved streetlamps with glowing bulbs
        val step = if (tier == GraphicsTier.SMOOTH) 26f else 18f
        var lz = -26f
        while (lz <= 26f) {
            for (side in listOf(-1f, 1f)) {
                val px = cx + side * 7.2f
                val pz = cz + lz
                metal.addBox(px, 3.2f, pz, 0.18f, 6.4f, 0.18f, 0.26f, 0.28f, 0.30f, 0.5f)
                metal.addBox(px - side * 0.95f, 6.32f, pz, 1.9f, 0.14f, 0.18f, 0.28f, 0.30f, 0.32f, 0.5f)
                emissive.addBox(px - side * 1.65f, 6.18f, pz, 0.52f, 0.14f, 0.34f, 1.0f, 0.88f, 0.56f)
                lamps.add(floatArrayOf(px - side * 1.65f, 6.0f, pz, 1.0f, 0.86f, 0.52f))
                obstacles.add(AabbObstacle.fromCenter(px, pz, 0.42f, 0.42f, 6.4f))
            }
            lz += step
        }

        // Traffic light gantry near crosswalk
        val tx = cx + 6.9f
        val tz = cz + 12.2f
        metal.addBox(tx, 2.7f, tz, 0.22f, 5.4f, 0.22f, 0.24f, 0.26f, 0.28f, 0.5f)
        obstacles.add(AabbObstacle.fromCenter(tx, tz, 0.45f, 0.45f, 5.4f))
        metal.addBox(tx - 1.5f, 5.2f, tz, 3.2f, 0.16f, 0.16f, 0.24f, 0.26f, 0.28f, 0.5f)
        metal.addBox(tx - 2.6f, 4.75f, tz, 0.36f, 1.05f, 0.34f, 0.14f, 0.14f, 0.16f, 0.5f)
        emissive.addBox(tx - 2.6f, 5.05f, tz + 0.18f, 0.18f, 0.18f, 0.05f, 1.0f, 0.16f, 0.12f)
        emissive.addBox(tx - 2.6f, 4.75f, tz + 0.18f, 0.18f, 0.18f, 0.05f, 1.0f, 0.72f, 0.12f)
    }

    private fun buildDetailedSedan(metal: MeshBuilder, glass: MeshBuilder, x: Float, z: Float, r: Float, g: Float, b: Float) {
        // Chassis, hood, trunk & cabin
        metal.addBox(x, 0.62f, z, 1.98f, 0.62f, 4.3f, r, g, b, 0.45f)
        metal.addBox(x, 1.22f, z - 0.15f, 1.72f, 0.62f, 2.15f, r * 0.92f, g * 0.92f, b * 0.92f, 0.45f)
        // Bumpers
        metal.addBox(x, 0.42f, z + 2.18f, 2.04f, 0.22f, 0.18f, 0.20f, 0.20f, 0.22f, 0.5f)
        metal.addBox(x, 0.42f, z - 2.18f, 2.04f, 0.22f, 0.18f, 0.20f, 0.20f, 0.22f, 0.5f)
        // Tinted windshield, rear glass & interior silhouette seatbacks
        glass.addBox(x, 1.22f, z + 0.93f, 1.56f, 0.48f, 0.06f, 0.20f, 0.28f, 0.36f, 0.5f)
        glass.addBox(x, 1.22f, z - 1.23f, 1.52f, 0.44f, 0.06f, 0.18f, 0.24f, 0.30f, 0.5f)
        // 4 wheels with dark tire + hubcap
        for (wx in listOf(-0.96f, 0.96f)) {
            for (wz in listOf(-1.32f, 1.32f)) {
                metal.addWheelX(x + wx, 0.36f, z + wz, 0.36f, 0.26f, 8, 0.12f, 0.12f, 0.13f)
            }
        }
    }

    private fun buildDetailedPickup(metal: MeshBuilder, glass: MeshBuilder, x: Float, z: Float, r: Float, g: Float, b: Float) {
        metal.addBox(x, 0.72f, z, 2.08f, 0.72f, 4.7f, r, g, b, 0.42f)
        metal.addBox(x, 1.40f, z + 0.45f, 1.88f, 0.72f, 1.95f, r * 0.94f, g * 0.94f, b * 0.94f, 0.42f)
        // Open truck bed cargo rails
        metal.addBox(x - 0.92f, 1.16f, z - 1.35f, 0.16f, 0.36f, 1.95f, r * 0.80f, g * 0.80f, b * 0.80f, 0.4f)
        metal.addBox(x + 0.92f, 1.16f, z - 1.35f, 0.16f, 0.36f, 1.95f, r * 0.80f, g * 0.80f, b * 0.80f, 0.4f)
        glass.addBox(x, 1.40f, z + 1.43f, 1.66f, 0.52f, 0.06f, 0.20f, 0.28f, 0.34f, 0.5f)
        for (wx in listOf(-1.02f, 1.02f)) {
            for (wz in listOf(-1.45f, 1.45f)) {
                metal.addWheelX(x + wx, 0.42f, z + wz, 0.42f, 0.30f, 8, 0.11f, 0.11f, 0.12f)
            }
        }
    }

    private fun buildDetailedBus(metal: MeshBuilder, glass: MeshBuilder, x: Float, z: Float) {
        // Iconic abandoned yellow survival bus matching concept reference
        metal.addBox(x, 1.55f, z, 2.58f, 2.25f, 8.6f, 0.84f, 0.64f, 0.14f, 0.30f)
        metal.addBox(x, 2.72f, z, 2.38f, 0.18f, 8.2f, 0.78f, 0.58f, 0.12f, 0.30f)
        // Side window strip
        glass.addBox(x - 1.30f, 2.02f, z + 0.2f, 0.04f, 0.66f, 6.8f, 0.16f, 0.22f, 0.26f, 0.5f)
        glass.addBox(x + 1.30f, 2.02f, z + 0.2f, 0.04f, 0.66f, 6.8f, 0.16f, 0.22f, 0.26f, 0.5f)
        // Windshield & bumpers
        glass.addBox(x, 2.02f, z + 4.31f, 2.15f, 0.76f, 0.06f, 0.18f, 0.24f, 0.28f, 0.5f)
        metal.addBox(x, 0.56f, z + 4.36f, 2.66f, 0.30f, 0.22f, 0.16f, 0.16f, 0.18f, 0.5f)
        metal.addBox(x, 0.56f, z - 4.36f, 2.66f, 0.30f, 0.22f, 0.16f, 0.16f, 0.18f, 0.5f)
        for (wx in listOf(-1.26f, 1.26f)) {
            for (wz in listOf(-2.8f, 2.8f)) {
                metal.addWheelX(x + wx, 0.48f, z + wz, 0.48f, 0.34f, 8, 0.11f, 0.11f, 0.12f)
            }
        }
    }

    private fun buildDesertDunesAndCacti(
        desert: MeshBuilder,
        bark: MeshBuilder,
        foliage: MeshBuilder,
        obstacles: MutableList<AabbObstacle>,
        cx: Float,
        cz: Float,
        tier: GraphicsTier
    ) {
        val duneCount = if (tier == GraphicsTier.SMOOTH) 6 else 10
        for (i in 0 until duneCount) {
            val a = i * (PI.toFloat() * 2f / duneCount)
            val d = 44f + (i % 3) * 18f
            val dx = cx + cos(a) * d
            val dz = cz + sin(a) * d
            desert.addEllipsoid(dx, -0.4f, dz, 14f + (i % 3) * 5f, 2.8f + (i % 2) * 1.4f, 9f + (i % 3) * 3f, 5, 8, 0.78f, 0.62f, 0.38f)
        }
        // Ribbed saguaro cacti
        for (i in 0 until 10) {
            val a = i * 0.628f + 0.2f
            val d = 24f + (i % 3) * 9f
            val kx = cx + cos(a) * d
            val kz = cz + sin(a) * d
            val h = 3.2f + (i % 3) * 0.8f
            foliage.addTaperedCylinderY(kx, 0f, kz, 0.28f, 0.24f, h, 7, 0.22f, 0.44f, 0.20f)
            foliage.addBox(kx + 0.55f, h * 0.58f, kz, 0.65f, 0.24f, 0.24f, 0.22f, 0.44f, 0.20f, 0.8f)
            foliage.addTaperedCylinderY(kx + 0.82f, h * 0.58f, kz, 0.16f, 0.14f, 1.05f, 6, 0.22f, 0.46f, 0.20f)
            if (i % 2 == 0) {
                foliage.addBox(kx - 0.50f, h * 0.42f, kz, 0.60f, 0.22f, 0.22f, 0.20f, 0.42f, 0.18f, 0.8f)
                foliage.addTaperedCylinderY(kx - 0.76f, h * 0.42f, kz, 0.15f, 0.13f, 0.92f, 6, 0.20f, 0.42f, 0.18f)
            }
            obstacles.add(AabbObstacle.fromCenter(kx, kz, 0.72f, 0.72f, h))
        }
        // Abandoned desert camp frame
        bark.addOrientedSegment(cx - 28f, 0f, cz + 26f, cx - 26f, 2.2f, cz + 28f, 0.10f, 0.10f, 5, 0.46f, 0.34f, 0.20f)
        obstacles.add(AabbObstacle.fromCenter(cx - 27f, cz + 27f, 1.4f, 1.4f, 2.2f))
    }

    private fun addSculptedRockCluster(
        concrete: MeshBuilder,
        foliage: MeshBuilder,
        x: Float,
        z: Float,
        scale: Float,
        r: Float,
        g: Float,
        b: Float,
        hasMoss: Boolean
    ) {
        concrete.addEllipsoid(x, 0.5f * scale, z, 1.35f * scale, 0.95f * scale, 1.05f * scale, 5, 7, r, g, b)
        concrete.addEllipsoid(x + 0.9f * scale, 0.35f * scale, z - 0.4f * scale, 0.78f * scale, 0.62f * scale, 0.82f * scale, 4, 6, r * 0.88f, g * 0.88f, b * 0.90f)
        if (hasMoss) {
            foliage.addEllipsoid(x - 0.2f * scale, 1.05f * scale, z + 0.1f * scale, 0.92f * scale, 0.24f * scale, 0.76f * scale, 3, 5, 0.20f, 0.40f, 0.16f)
        }
    }

    private fun addDetailedTree(
        bark: MeshBuilder,
        foliage: MeshBuilder,
        x: Float,
        z: Float,
        scale: Float,
        isPine: Boolean,
        isSnow: Boolean
    ) {
        val h = 5.4f * scale
        // Tapered trunk with flared roots
        bark.addTaperedCylinderY(x, 0f, z, 0.52f * scale, 0.18f * scale, h, 7, 0.34f, 0.24f, 0.16f)
        val (fr, fg, fb) = if (isSnow) Triple(0.58f, 0.66f, 0.62f) else Triple(0.14f, 0.34f, 0.16f)
        if (isPine) {
            for (tier in 0 until 3) {
                val ty = h * (0.42f + tier * 0.22f)
                val tw = (2.4f - tier * 0.55f) * scale
                foliage.addTaperedCylinderY(x, ty, z, tw, 0.14f * scale, 2.3f * scale, 7, fr, fg + tier * 0.04f, fb)
            }
        } else {
            bark.addOrientedSegment(x, h * 0.58f, z, x - 0.85f * scale, h * 0.82f, z + 0.45f * scale, 0.14f * scale, 0.06f * scale, 5, 0.34f, 0.24f, 0.16f)
            bark.addOrientedSegment(x, h * 0.55f, z, x + 0.88f * scale, h * 0.80f, z - 0.48f * scale, 0.14f * scale, 0.06f * scale, 5, 0.34f, 0.24f, 0.16f)
            foliage.addEllipsoid(x, h * 0.95f, z, 2.3f * scale, 1.8f * scale, 2.1f * scale, 5, 7, fr, fg + 0.06f, fb)
            foliage.addEllipsoid(x + 1.0f * scale, h * 0.80f, z - 0.6f * scale, 1.5f * scale, 1.2f * scale, 1.4f * scale, 4, 6, fr * 0.92f, fg + 0.02f, fb)
            foliage.addEllipsoid(x - 0.95f * scale, h * 0.82f, z + 0.55f * scale, 1.45f * scale, 1.15f * scale, 1.35f * scale, 4, 6, fr * 0.88f, fg + 0.04f, fb)
        }
    }

    private fun addDeadDesertTree(bark: MeshBuilder, x: Float, z: Float, scale: Float) {
        bark.addTaperedCylinderY(x, 0f, z, 0.32f * scale, 0.14f * scale, 3.8f * scale, 6, 0.42f, 0.32f, 0.22f)
        bark.addOrientedSegment(x, 2.4f * scale, z, x + 1.3f * scale, 3.6f * scale, z + 0.4f * scale, 0.11f * scale, 0.05f * scale, 5, 0.40f, 0.30f, 0.20f)
        bark.addOrientedSegment(x, 2.0f * scale, z, x - 1.1f * scale, 3.2f * scale, z - 0.5f * scale, 0.10f * scale, 0.05f * scale, 5, 0.40f, 0.30f, 0.20f)
    }

    private fun addShippingContainer(metal: MeshBuilder, x: Float, z: Float, r: Float, g: Float, b: Float) {
        metal.addBox(x, 1.35f, z, 2.5f, 2.7f, 6.0f, r, g, b, 0.30f)
        // Corrugated ribs
        for (rz in listOf(-2.0f, -0.7f, 0.6f, 1.9f)) {
            metal.addBox(x, 1.35f, z + rz, 2.58f, 2.55f, 0.16f, r * 0.85f, g * 0.85f, b * 0.85f, 0.5f)
        }
    }

    private fun addBarrelCluster(metal: MeshBuilder, x: Float, z: Float) {
        metal.addTaperedCylinderY(x, 0f, z, 0.38f, 0.38f, 1.05f, 8, 0.72f, 0.22f, 0.16f)
        metal.addTaperedCylinderY(x + 0.84f, 0f, z + 0.30f, 0.38f, 0.38f, 1.05f, 8, 0.28f, 0.42f, 0.54f)
        metal.addTaperedCylinderY(x + 0.26f, 0f, z + 0.86f, 0.38f, 0.38f, 1.05f, 8, 0.66f, 0.54f, 0.18f)
    }
}
