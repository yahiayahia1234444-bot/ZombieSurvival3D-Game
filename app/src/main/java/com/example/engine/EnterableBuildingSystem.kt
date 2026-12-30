package com.example.engine

import com.example.game.model.BiomeFamily
import com.example.game.model.GraphicsTier
import com.example.game.model.ZoneId
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Room types inside enterable multi-room, multi-floor survival buildings.
 */
enum class RoomType(val labelAr: String, val labelEn: String) {
    LIVING_ROOM("غرفة المعيشة", "Living Room"),
    KITCHEN("المطبخ", "Kitchen"),
    BEDROOM("غرفة النوم", "Bedroom"),
    BATHROOM("الحمام", "Bathroom"),
    OFFICE("المكتب", "Office"),
    WAREHOUSE("المستودع", "Warehouse"),
    CORRIDOR("الممر", "Corridor"),
    ROOFTOP("السطح", "Rooftop")
}

data class SolidWallBox(
    val minX: Float,
    val maxX: Float,
    val minY: Float,
    val maxY: Float,
    val minZ: Float,
    val maxZ: Float
) {
    fun overlapsCircleAtHeight(cx: Float, cz: Float, entityY: Float, radius: Float, entityHeight: Float = 1.75f): Boolean {
        if (entityY + entityHeight <= minY + 0.08f || entityY >= maxY - 0.08f) return false
        val clampedX = cx.coerceIn(minX, maxX)
        val clampedZ = cz.coerceIn(minZ, maxZ)
        val dx = cx - clampedX
        val dz = cz - clampedZ
        return dx * dx + dz * dz < radius * radius
    }

    fun rayIntersectDistance3D(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        maxDist: Float
    ): Float? {
        var tMin = 0f
        var tMax = maxDist

        fun slab(o: Float, d: Float, lo: Float, hi: Float): Boolean {
            if (abs(d) < 1e-6f) return o in lo..hi
            val inv = 1f / d
            var t1 = (lo - o) * inv
            var t2 = (hi - o) * inv
            if (t1 > t2) {
                val tmp = t1; t1 = t2; t2 = tmp
            }
            tMin = maxOf(tMin, t1)
            tMax = minOf(tMax, t2)
            return tMin <= tMax
        }

        if (!slab(ox, dx, minX, maxX)) return null
        if (!slab(oy, dy, minY, maxY)) return null
        if (!slab(oz, dz, minZ, maxZ)) return null
        return if (tMin in 0f..maxDist) tMin else null
    }
}

/**
 * Walkable elevated floor slab or ramp/staircase connecting multi-floor interiors.
 */
data class FloorSurface(
    val minX: Float,
    val maxX: Float,
    val minZ: Float,
    val maxZ: Float,
    val startY: Float,
    val endY: Float = startY,
    /** "NONE" for flat floor slab, "Z_NEG"/"Z_POS"/"X_POS"/"X_NEG" for climbing direction. */
    val slopeAxis: String = "NONE"
) {
    fun containsXZ(x: Float, z: Float, pad: Float = 0.08f): Boolean =
        x in (minX - pad)..(maxX + pad) && z in (minZ - pad)..(maxZ + pad)

    fun heightAt(x: Float, z: Float): Float = when (slopeAxis) {
        "Z_NEG" -> {
            val t = ((maxZ - z) / (maxZ - minZ).coerceAtLeast(0.01f)).coerceIn(0f, 1f)
            startY + (endY - startY) * t
        }
        "Z_POS" -> {
            val t = ((z - minZ) / (maxZ - minZ).coerceAtLeast(0.01f)).coerceIn(0f, 1f)
            startY + (endY - startY) * t
        }
        "X_POS" -> {
            val t = ((x - minX) / (maxX - minX).coerceAtLeast(0.01f)).coerceIn(0f, 1f)
            startY + (endY - startY) * t
        }
        "X_NEG" -> {
            val t = ((maxX - x) / (maxX - minX).coerceAtLeast(0.01f)).coerceIn(0f, 1f)
            startY + (endY - startY) * t
        }
        else -> startY
    }
}

data class InteractiveDoor(
    val id: String,
    val hingeX: Float,
    val hingeY: Float,
    val hingeZ: Float,
    val width: Float,
    val height: Float,
    val thickness: Float = 0.14f,
    /** Closed yaw in degrees (0 = extends along +X, 90 = extends along -Z). */
    val closedYawDeg: Float,
    val openDeltaYawDeg: Float = 92f,
    var isOpen: Boolean = false,
    var openProgress: Float = 0f,
    val isMetal: Boolean = false
) {
    val currentYawDeg: Float get() = closedYawDeg + openDeltaYawDeg * openProgress

    fun centerXZ(): Pair<Float, Float> {
        val rad = Math.toRadians(currentYawDeg.toDouble())
        val cx = hingeX + cos(rad).toFloat() * (width * 0.5f)
        val cz = hingeZ - sin(rad).toFloat() * (width * 0.5f)
        return cx to cz
    }

    fun closedCenterXZ(): Pair<Float, Float> {
        val rad = Math.toRadians(closedYawDeg.toDouble())
        val cx = hingeX + cos(rad).toFloat() * (width * 0.5f)
        val cz = hingeZ - sin(rad).toFloat() * (width * 0.5f)
        return cx to cz
    }

    fun blocksCircle(cx: Float, cz: Float, entityY: Float, radius: Float): Boolean {
        if (openProgress >= 0.70f) return false
        if (entityY + 1.7f <= hingeY || entityY >= hingeY + height - 0.05f) return false
        val rad = Math.toRadians(currentYawDeg.toDouble())
        val ex = hingeX + cos(rad).toFloat() * width
        val ez = hingeZ - sin(rad).toFloat() * width
        // Closest point on door segment to circle center
        val segX = ex - hingeX
        val segZ = ez - hingeZ
        val lenSq = (segX * segX + segZ * segZ).coerceAtLeast(0.0001f)
        val t = (((cx - hingeX) * segX + (cz - hingeZ) * segZ) / lenSq).coerceIn(0f, 1f)
        val px = hingeX + segX * t
        val pz = hingeZ + segZ * t
        val dx = cx - px
        val dz = cz - pz
        val minDist = radius + thickness * 0.5f
        return dx * dx + dz * dz < minDist * minDist
    }

    /**
     * Tests a 3D ray against the closed/mostly-closed door panel segment.
     * Returns null when the door is open enough for bullets to pass through.
     */
    fun rayIntersectDistance3D(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        maxDist: Float
    ): Float? {
        if (openProgress >= 0.70f) return null
        val rad = Math.toRadians(currentYawDeg.toDouble())
        val ux = cos(rad).toFloat()
        val uz = -sin(rad).toFloat()
        // Normal to door face in XZ
        val nx = -uz
        val nz = ux
        val denom = dx * nx + dz * nz
        if (abs(denom) < 1e-5f) return null
        val t = ((hingeX - ox) * nx + (hingeZ - oz) * nz) / denom
        if (t < 0f || t > maxDist) return null
        val hy = oy + dy * t
        if (hy < hingeY || hy > hingeY + height) return null
        val hx = ox + dx * t - hingeX
        val hz = oz + dz * t - hingeZ
        val along = hx * ux + hz * uz
        return if (along in -thickness..width + thickness) t else null
    }
}

enum class InteriorContainerKind(val labelAr: String, val labelEn: String) {
    CABINET("خزانة مؤن", "Supply Cabinet"),
    LOCKER("خزانة عسكرية", "Tactical Locker"),
    DESK("مكتب تفتيش", "Office Desk"),
    CRATE("صندوق معدات", "Equipment Crate"),
    FRIDGE("ثلاجة", "Refrigerator")
}

data class LootableContainer(
    val id: String,
    val kind: InteriorContainerKind,
    val x: Float,
    val y: Float,
    val z: Float,
    var looted: Boolean = false
)

data class InteriorRoomDef(
    val roomType: RoomType,
    val minX: Float,
    val maxX: Float,
    val minZ: Float,
    val maxZ: Float,
    val floorY: Float
)

data class EnterableBuildingInstance(
    val id: String,
    val zone: ZoneId,
    val minX: Float,
    val maxX: Float,
    val minZ: Float,
    val maxZ: Float,
    val roofY: Float,
    val rooms: List<InteriorRoomDef>,
    val walls: List<SolidWallBox>,
    val floors: List<FloorSurface>,
    val doors: List<InteractiveDoor>,
    val containers: List<LootableContainer>,
    val lightPoints: List<FloatArray> // (x, y, z, r, g, b)
) {
    fun containsXZ(x: Float, z: Float, entityY: Float): Boolean =
        x in minX..maxX && z in minZ..maxZ && entityY < roofY + 0.5f
}

data class BuildingMeshes(
    val concrete: SimpleMesh,
    val brick: SimpleMesh,
    val wood: SimpleMesh,
    val metal: SimpleMesh,
    val plaster: SimpleMesh,
    val glass: SimpleMesh,
    val emissive: SimpleMesh,
    val roof: SimpleMesh,
    val doorWoodMesh: SimpleMesh,
    val doorMetalMesh: SimpleMesh
)

sealed class BuildingInteraction {
    data class ToggleDoor(val buildingId: String, val door: InteractiveDoor) : BuildingInteraction()
    data class LootContainer(val buildingId: String, val container: LootableContainer) : BuildingInteraction()
}

data class ZoneEnterableData(
    val zone: ZoneId,
    val buildings: List<EnterableBuildingInstance>,
    val meshes: BuildingMeshes,
    val detailTier: GraphicsTier
)

/**
 * Builds real enterable multi-room, multi-floor buildings with solid wall collision,
 * interior rooms (living room, kitchen, bedroom, bathroom, office, warehouse, corridor),
 * walkable stairs connecting floor 1 and floor 2, furniture, animated hinged doors,
 * and one-time lootable indoor containers.
 */
object EnterableBuildingSystem {

    private val zoneCache = mutableMapOf<ZoneId, ZoneEnterableData>()

    fun getOrCreate(zone: ZoneId, tier: GraphicsTier = GraphicsTier.STANDARD): ZoneEnterableData {
        val existing = zoneCache[zone]
        if (existing != null && existing.detailTier == tier) return existing
        val built = buildForZone(zone, tier)
        zoneCache[zone] = built
        return built
    }

    /** Reset door/container states cleanly at match start while reusing heavy meshes when possible. */
    fun resetInteractiveState(zone: ZoneId) {
        val data = zoneCache[zone] ?: return
        data.buildings.forEach { b ->
            b.doors.forEach { d ->
                d.isOpen = false
                d.openProgress = 0f
            }
            b.containers.forEach { c ->
                c.looted = false
            }
        }
    }

    fun updateDoors(zone: ZoneId, dt: Float) {
        val data = zoneCache[zone] ?: return
        val speed = dt * 3.8f
        for (b in data.buildings) {
            for (d in b.doors) {
                val target = if (d.isOpen) 1f else 0f
                if (abs(d.openProgress - target) > 0.002f) {
                    d.openProgress = if (d.openProgress < target) {
                        minOf(target, d.openProgress + speed)
                    } else {
                        maxOf(target, d.openProgress - speed)
                    }
                }
            }
        }
    }

    fun blocksCircle(zone: ZoneId, cx: Float, cz: Float, entityY: Float, radius: Float): Boolean {
        val data = zoneCache[zone] ?: return false
        for (b in data.buildings) {
            // Fast broad-phase check
            if (cx < b.minX - 2f || cx > b.maxX + 2f || cz < b.minZ - 2f || cz > b.maxZ + 2f) continue
            for (w in b.walls) {
                if (w.overlapsCircleAtHeight(cx, cz, entityY, radius)) return true
            }
            for (d in b.doors) {
                if (d.blocksCircle(cx, cz, entityY, radius)) return true
            }
        }
        return false
    }

    /**
     * Computes nearest ray intersection distance against all solid building walls and
     * closed/mostly-closed doors in the specified zone so bullets cannot shoot through interiors.
     */
    fun nearestHitDistance(
        zone: ZoneId,
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        maxDist: Float
    ): Float {
        val data = zoneCache[zone] ?: return maxDist
        var best = maxDist
        for (b in data.buildings) {
            for (w in b.walls) {
                val d = w.rayIntersectDistance3D(ox, oy, oz, dx, dy, dz, best)
                if (d != null && d < best) best = d
            }
            for (door in b.doors) {
                val d = door.rayIntersectDistance3D(ox, oy, oz, dx, dy, dz, best)
                if (d != null && d < best) best = d
            }
        }
        return best
    }

    /**
     * Computes exact walkable floor height including interior floors, multi-floor stairs,
     * and upper-floor balconies. Returns 0f on open ground.
     */
    fun groundHeightAt(zone: ZoneId, x: Float, z: Float, currentY: Float): Float {
        val data = zoneCache[zone] ?: return 0f
        var best = 0f
        val maxStepUp = currentY + 1.15f
        for (b in data.buildings) {
            if (x < b.minX - 1.5f || x > b.maxX + 1.5f || z < b.minZ - 1.5f || z > b.maxZ + 1.5f) continue
            for (f in b.floors) {
                if (f.containsXZ(x, z)) {
                    val h = f.heightAt(x, z)
                    if (h <= maxStepUp && h > best) {
                        best = h
                    }
                }
            }
        }
        return best
    }

    fun isInsideBuilding(zone: ZoneId, x: Float, z: Float, entityY: Float): EnterableBuildingInstance? {
        val data = zoneCache[zone] ?: return null
        return data.buildings.firstOrNull { it.containsXZ(x, z, entityY) }
    }

    fun currentRoomType(zone: ZoneId, x: Float, z: Float, entityY: Float): RoomType? {
        val b = isInsideBuilding(zone, x, z, entityY) ?: return null
        return b.rooms.firstOrNull {
            x in it.minX..it.maxX && z in it.minZ..it.maxZ && abs(entityY - it.floorY) < 2.2f
        }?.roomType
    }

    fun findNearestInteraction(zone: ZoneId, x: Float, z: Float, entityY: Float, maxRange: Float = 3.6f): BuildingInteraction? {
        val data = zoneCache[zone] ?: return null
        var bestDist = maxRange
        var best: BuildingInteraction? = null
        for (b in data.buildings) {
            for (d in b.doors) {
                if (abs(entityY - d.hingeY) > 2.2f) continue
                val (cx, cz) = d.closedCenterXZ()
                val dist = Math3D.dist2D(x, z, cx, cz)
                if (dist <= bestDist) {
                    bestDist = dist
                    best = BuildingInteraction.ToggleDoor(b.id, d)
                }
            }
            for (c in b.containers) {
                if (c.looted) continue
                if (abs(entityY - c.y) > 2.0f) continue
                val dist = Math3D.dist2D(x, z, c.x, c.z)
                if (dist <= bestDist) {
                    bestDist = dist
                    best = BuildingInteraction.LootContainer(b.id, c)
                }
            }
        }
        return best
    }

    fun toggleDoor(door: InteractiveDoor): Boolean {
        door.isOpen = !door.isOpen
        return door.isOpen
    }

    fun promptLabel(interaction: BuildingInteraction, isAr: Boolean): String = when (interaction) {
        is BuildingInteraction.ToggleDoor -> {
            if (interaction.door.isOpen) {
                if (isAr) "إغلاق الباب" else "Close Door"
            } else {
                if (isAr) "فتح الباب" else "Open Door"
            }
        }
        is BuildingInteraction.LootContainer -> {
            if (isAr) "تفتيش ${interaction.container.kind.labelAr}" else "Search ${interaction.container.kind.labelEn}"
        }
    }

    fun buildForZone(zone: ZoneId, tier: GraphicsTier): ZoneEnterableData {
        val concrete = MeshBuilder(6144)
        val brick = MeshBuilder(6144)
        val wood = MeshBuilder(6144)
        val metal = MeshBuilder(4096)
        val plaster = MeshBuilder(6144)
        val glass = MeshBuilder(2048)
        val emissive = MeshBuilder(1024)
        val roof = MeshBuilder(2048)
        val buildings = mutableListOf<EnterableBuildingInstance>()

        val cx = zone.centerX
        val cz = zone.centerZ

        when (zone.biomeFamily) {
            BiomeFamily.CITY, BiomeFamily.HIGHWAY -> {
                // Primary 2-story enterable Safehouse / Apartment positioned cleanly west-north of spawn
                buildings.add(
                    buildTwoStoryHouse(
                        id = "${zone.name}_safehouse",
                        zone = zone,
                        ox = cx - 22f,
                        oz = cz - 14f,
                        concrete = concrete, brick = brick, wood = wood, metal = metal,
                        plaster = plaster, glass = glass, emissive = emissive, roof = roof
                    )
                )
                // Secondary enterable Warehouse on east side
                buildings.add(
                    buildEnterableWarehouse(
                        id = "${zone.name}_warehouse",
                        zone = zone,
                        ox = cx + 24f,
                        oz = cz - 18f,
                        concrete = concrete, brick = brick, wood = wood, metal = metal,
                        plaster = plaster, glass = glass, emissive = emissive, roof = roof
                    )
                )
            }
            BiomeFamily.INDUSTRIAL, BiomeFamily.MILITARY, BiomeFamily.RESTRICTED -> {
                buildings.add(
                    buildEnterableWarehouse(
                        id = "${zone.name}_depot",
                        zone = zone,
                        ox = cx - 23f,
                        oz = cz - 15f,
                        concrete = concrete, brick = brick, wood = wood, metal = metal,
                        plaster = plaster, glass = glass, emissive = emissive, roof = roof
                    )
                )
                buildings.add(
                    buildCommandOffice(
                        id = "${zone.name}_office",
                        zone = zone,
                        ox = cx + 22f,
                        oz = cz - 12f,
                        concrete = concrete, brick = brick, wood = wood, metal = metal,
                        plaster = plaster, glass = glass, emissive = emissive, roof = roof
                    )
                )
            }
            BiomeFamily.HOSPITAL, BiomeFamily.LAB -> {
                buildings.add(
                    buildCommandOffice(
                        id = "${zone.name}_clinic",
                        zone = zone,
                        ox = cx - 22f,
                        oz = cz - 14f,
                        concrete = concrete, brick = brick, wood = wood, metal = metal,
                        plaster = plaster, glass = glass, emissive = emissive, roof = roof
                    )
                )
                buildings.add(
                    buildTwoStoryHouse(
                        id = "${zone.name}_quarters",
                        zone = zone,
                        ox = cx + 24f,
                        oz = cz - 16f,
                        concrete = concrete, brick = brick, wood = wood, metal = metal,
                        plaster = plaster, glass = glass, emissive = emissive, roof = roof
                    )
                )
            }
            else -> {
                // Forest / Village / Desert / Mountain / Coast -> 2-story Survivor House + Outpost Shed
                buildings.add(
                    buildTwoStoryHouse(
                        id = "${zone.name}_cabin",
                        zone = zone,
                        ox = cx - 21f,
                        oz = cz - 14f,
                        concrete = concrete, brick = brick, wood = wood, metal = metal,
                        plaster = plaster, glass = glass, emissive = emissive, roof = roof
                    )
                )
                buildings.add(
                    buildCommandOffice(
                        id = "${zone.name}_outpost",
                        zone = zone,
                        ox = cx + 22f,
                        oz = cz - 15f,
                        concrete = concrete, brick = brick, wood = wood, metal = metal,
                        plaster = plaster, glass = glass, emissive = emissive, roof = roof
                    )
                )
            }
        }

        // Shared unit-pivot door meshes (origin at hinge x=0, y=0, z=0; extends +X width=1, +Y height=1)
        val doorWood = MeshBuilder(512).apply {
            addBox(0.5f, 0.5f, 0f, 1.0f, 1.0f, 0.12f, 0.48f, 0.31f, 0.18f, 1.0f)
            // Recessed door panels
            addBox(0.5f, 0.72f, 0.065f, 0.68f, 0.32f, 0.02f, 0.38f, 0.24f, 0.14f, 1.0f)
            addBox(0.5f, 0.28f, 0.065f, 0.68f, 0.34f, 0.02f, 0.38f, 0.24f, 0.14f, 1.0f)
            addBox(0.5f, 0.72f, -0.065f, 0.68f, 0.32f, 0.02f, 0.38f, 0.24f, 0.14f, 1.0f)
            addBox(0.5f, 0.28f, -0.065f, 0.68f, 0.34f, 0.02f, 0.38f, 0.24f, 0.14f, 1.0f)
            // Brass door handles both sides
            addBox(0.84f, 0.47f, 0.085f, 0.09f, 0.04f, 0.05f, 0.85f, 0.70f, 0.26f, 1.0f)
            addBox(0.84f, 0.47f, -0.085f, 0.09f, 0.04f, 0.05f, 0.85f, 0.70f, 0.26f, 1.0f)
        }.build()

        val doorMetal = MeshBuilder(512).apply {
            addBox(0.5f, 0.5f, 0f, 1.0f, 1.0f, 0.14f, 0.36f, 0.40f, 0.42f, 1.0f)
            addBox(0.5f, 0.86f, 0.075f, 0.90f, 0.08f, 0.02f, 0.52f, 0.22f, 0.16f, 1.0f)
            addBox(0.5f, 0.50f, 0.075f, 0.90f, 0.08f, 0.02f, 0.24f, 0.26f, 0.28f, 1.0f)
            // Reinforced window slit + steel handle
            addBox(0.5f, 0.72f, 0.08f, 0.42f, 0.16f, 0.02f, 0.58f, 0.74f, 0.86f, 1.0f)
            addBox(0.84f, 0.46f, 0.09f, 0.10f, 0.05f, 0.05f, 0.78f, 0.80f, 0.84f, 1.0f)
            addBox(0.84f, 0.46f, -0.09f, 0.10f, 0.05f, 0.05f, 0.78f, 0.80f, 0.84f, 1.0f)
        }.build()

        return ZoneEnterableData(
            zone = zone,
            buildings = buildings,
            meshes = BuildingMeshes(
                concrete = concrete.build(),
                brick = brick.build(),
                wood = wood.build(),
                metal = metal.build(),
                plaster = plaster.build(),
                glass = glass.build(),
                emissive = emissive.build(),
                roof = roof.build(),
                doorWoodMesh = doorWood,
                doorMetalMesh = doorMetal
            ),
            detailTier = tier
        )
    }

    /**
     * Full 2-story enterable house:
     * - Ground floor (14m x 12m, height 3.4m): Living Room, Kitchen, Bathroom, Stair Corridor
     * - Second floor (y=3.4m, roof y=6.8m): Bedroom, Office, Upper Hallway + Balcony rail
     * - Front door, interior bathroom/bedroom doors, full furniture, lootable cabinets & warm ceiling bulbs.
     */
    private fun buildTwoStoryHouse(
        id: String,
        zone: ZoneId,
        ox: Float,
        oz: Float,
        concrete: MeshBuilder,
        brick: MeshBuilder,
        wood: MeshBuilder,
        metal: MeshBuilder,
        plaster: MeshBuilder,
        glass: MeshBuilder,
        emissive: MeshBuilder,
        roof: MeshBuilder
    ): EnterableBuildingInstance {
        val hw = 7.0f
        val hd = 6.0f
        val minX = ox - hw; val maxX = ox + hw
        val minZ = oz - hd; val maxZ = oz + hd
        val wallT = 0.34f
        val f1H = 3.4f
        val f2Y = 3.4f
        val f2H = 3.4f
        val roofY = f2Y + f2H
        val walls = mutableListOf<SolidWallBox>()
        val floors = mutableListOf<FloorSurface>()
        val doors = mutableListOf<InteractiveDoor>()
        val containers = mutableListOf<LootableContainer>()
        val lights = mutableListOf<FloatArray>()

        fun addWall(mb: MeshBuilder, x0: Float, x1: Float, y0: Float, y1: Float, z0: Float, z1: Float, r: Float, g: Float, b: Float) {
            val sx = (x1 - x0).coerceAtLeast(0.08f)
            val sy = (y1 - y0).coerceAtLeast(0.08f)
            val sz = (z1 - z0).coerceAtLeast(0.08f)
            mb.addBox((x0 + x1) * 0.5f, (y0 + y1) * 0.5f, (z0 + z1) * 0.5f, sx, sy, sz, r, g, b, 0.32f)
            walls.add(SolidWallBox(minOf(x0, x1), maxOf(x0, x1), y0, y1, minOf(z0, z1), maxOf(z0, z1)))
        }

        // Foundation slab & wooden ground floor (y = 0.08 so z-fighting never happens)
        concrete.addBox(ox, 0.04f, oz, hw * 2f + 0.6f, 0.08f, hd * 2f + 0.6f, 0.42f, 0.41f, 0.39f, 0.28f)
        wood.addBox(ox, 0.09f, oz, hw * 2f - 0.1f, 0.05f, hd * 2f - 0.1f, 0.56f, 0.40f, 0.26f, 0.42f)
        floors.add(FloorSurface(minX, maxX, minZ, maxZ, 0.10f))

        // Exterior brick walls — Front (maxZ) with 2.0m wide doorway centered at ox - 1.0..ox + 1.0
        addWall(brick, minX, ox - 1.0f, 0f, f1H, maxZ - wallT, maxZ, 0.58f, 0.42f, 0.34f)
        addWall(brick, ox + 1.0f, maxX, 0f, f1H, maxZ - wallT, maxZ, 0.58f, 0.42f, 0.34f)
        // Lintel above front door
        brick.addBox(ox, 2.95f, maxZ - wallT * 0.5f, 2.1f, 0.90f, wallT, 0.52f, 0.38f, 0.30f, 0.32f)
        // Glass windows on front facade
        glass.addBox(ox - 4.0f, 1.85f, maxZ + 0.02f, 2.2f, 1.35f, 0.06f, 0.55f, 0.72f, 0.84f, 0.5f)
        glass.addBox(ox + 4.0f, 1.85f, maxZ + 0.02f, 2.2f, 1.35f, 0.06f, 0.55f, 0.72f, 0.84f, 0.5f)
        // Back wall + side walls ground floor
        addWall(brick, minX, maxX, 0f, f1H, minZ, minZ + wallT, 0.54f, 0.40f, 0.32f)
        addWall(brick, minX, minX + wallT, 0f, f1H, minZ, maxZ, 0.56f, 0.41f, 0.33f)
        addWall(brick, maxX - wallT, maxX, 0f, f1H, minZ, maxZ, 0.56f, 0.41f, 0.33f)
        // Concrete corner pilasters for architectural realism
        for (sx in listOf(minX, maxX)) {
            for (sz in listOf(minZ, maxZ)) {
                concrete.addBox(sx, roofY * 0.5f, sz, 0.52f, roofY, 0.52f, 0.48f, 0.46f, 0.44f, 0.25f)
            }
        }

        // Front porch step & overhang awning
        concrete.addBox(ox, 0.05f, maxZ + 1.1f, 3.8f, 0.10f, 2.0f, 0.48f, 0.46f, 0.43f, 0.35f)
        metal.addBox(ox, 2.85f, maxZ + 0.9f, 3.4f, 0.12f, 1.8f, 0.34f, 0.36f, 0.38f, 0.45f)
        metal.addBox(ox - 1.55f, 1.45f, maxZ + 1.65f, 0.12f, 2.8f, 0.12f, 0.32f, 0.34f, 0.36f, 0.45f)
        metal.addBox(ox + 1.55f, 1.45f, maxZ + 1.65f, 0.12f, 2.8f, 0.12f, 0.32f, 0.34f, 0.36f, 0.45f)

        // Interactive Front Door
        doors.add(
            InteractiveDoor(
                id = "${id}_front_door",
                hingeX = ox - 0.96f,
                hingeY = 0.10f,
                hingeZ = maxZ - 0.17f,
                width = 1.92f,
                height = 2.40f,
                closedYawDeg = 0f,
                openDeltaYawDeg = 94f,
                isMetal = false
            )
        )

        // Interior ground-floor partition walls separating Living Room / Kitchen / Bathroom
        // Bathroom corner (back-left: ox-6.7 .. ox-2.2, oz-5.7 .. oz-1.8)
        addWall(plaster, ox - 2.3f, ox - 2.0f, 0f, f1H, minZ + wallT, oz - 1.8f, 0.76f, 0.75f, 0.70f)
        addWall(plaster, minX + wallT, ox - 4.0f, 0f, f1H, oz - 2.0f, oz - 1.72f, 0.76f, 0.75f, 0.70f)
        // Bathroom door
        doors.add(
            InteractiveDoor(
                id = "${id}_bath_door",
                hingeX = ox - 3.96f,
                hingeY = 0.10f,
                hingeZ = oz - 1.86f,
                width = 1.55f,
                height = 2.30f,
                closedYawDeg = 0f,
                openDeltaYawDeg = -90f,
                isMetal = false
            )
        )
        // Kitchen / Living room divider bar
        addWall(plaster, ox + 1.8f, ox + 2.08f, 0f, 1.15f, oz - 5.5f, oz - 0.8f, 0.78f, 0.74f, 0.68f)

        // === LIVING ROOM FURNITURE (front-left) ===
        // L-shaped sofa + coffee table + rug + TV stand
        wood.addBox(ox - 4.2f, 0.13f, oz + 2.0f, 3.6f, 0.04f, 2.5f, 0.56f, 0.24f, 0.22f, 0.5f) // carpet rug
        plaster.addBox(ox - 5.2f, 0.48f, oz + 2.0f, 0.95f, 0.58f, 2.6f, 0.36f, 0.42f, 0.48f, 0.6f) // sofa base
        plaster.addBox(ox - 5.58f, 0.88f, oz + 2.0f, 0.26f, 0.72f, 2.6f, 0.30f, 0.36f, 0.42f, 0.6f) // sofa back
        wood.addBox(ox - 3.9f, 0.42f, oz + 2.0f, 1.1f, 0.10f, 1.7f, 0.46f, 0.30f, 0.18f, 0.6f) // coffee table
        wood.addBox(ox - 2.35f, 0.46f, oz + 2.0f, 0.55f, 0.72f, 1.9f, 0.34f, 0.22f, 0.14f, 0.6f) // TV stand
        metal.addBox(ox - 2.35f, 1.25f, oz + 2.0f, 0.10f, 0.88f, 1.55f, 0.14f, 0.16f, 0.18f, 0.5f) // TV screen

        // === KITCHEN FURNITURE (back-center) ===
        wood.addBox(ox + 0.1f, 0.54f, oz - 5.0f, 3.4f, 0.92f, 0.82f, 0.66f, 0.60f, 0.50f, 0.5f) // counter
        concrete.addBox(ox + 0.1f, 1.02f, oz - 5.0f, 3.46f, 0.08f, 0.88f, 0.76f, 0.78f, 0.80f, 0.5f) // countertop
        metal.addBox(ox + 2.5f, 0.95f, oz - 4.9f, 0.90f, 1.78f, 0.82f, 0.82f, 0.84f, 0.86f, 0.5f) // fridge
        // Dining table + 2 chairs
        wood.addBox(ox + 0.2f, 0.76f, oz - 2.4f, 1.85f, 0.10f, 1.15f, 0.52f, 0.34f, 0.20f, 0.6f)
        for (lx in listOf(-0.75f, 0.75f)) {
            for (lz in listOf(-0.42f, 0.42f)) {
                wood.addBox(ox + 0.2f + lx, 0.40f, oz - 2.4f + lz, 0.12f, 0.72f, 0.12f, 0.40f, 0.26f, 0.16f, 0.5f)
            }
        }
        wood.addBox(ox + 0.2f, 0.44f, oz - 1.3f, 0.48f, 0.08f, 0.48f, 0.44f, 0.28f, 0.18f, 0.5f)
        wood.addBox(ox + 0.2f, 0.44f, oz - 3.5f, 0.48f, 0.08f, 0.48f, 0.44f, 0.28f, 0.18f, 0.5f)

        // === BATHROOM FIXTURES (back-left) ===
        concrete.addBox(ox - 5.4f, 0.38f, oz - 4.8f, 1.95f, 0.62f, 0.95f, 0.88f, 0.90f, 0.92f, 0.5f) // bathtub
        concrete.addBox(ox - 3.1f, 0.72f, oz - 5.15f, 0.78f, 0.82f, 0.56f, 0.86f, 0.88f, 0.90f, 0.5f) // vanity sink
        glass.addBox(ox - 3.1f, 1.65f, oz - 5.46f, 0.68f, 0.82f, 0.04f, 0.72f, 0.86f, 0.94f, 0.5f) // mirror

        // === STAIRCASE (east interior wall, climbs along -Z from maxZ-1.5 down to minZ+1.6) ===
        val stairX0 = ox + 4.3f
        val stairX1 = maxX - wallT - 0.15f
        val stairZStart = oz + 4.6f
        val stairZEnd = oz - 1.4f
        val steps = 11
        for (i in 0 until steps) {
            val t = (i + 0.5f) / steps
            val sy = f2Y * ((i + 1).toFloat() / steps)
            val sz = stairZStart + (stairZEnd - stairZStart) * t
            wood.addBox((stairX0 + stairX1) * 0.5f, sy * 0.5f, sz, stairX1 - stairX0, sy, 0.58f, 0.48f, 0.32f, 0.18f, 0.45f)
        }
        // Stair handrail
        metal.addBox(stairX0, f2Y * 0.5f + 0.9f, (stairZStart + stairZEnd) * 0.5f, 0.08f, 0.08f, stairZStart - stairZEnd, 0.28f, 0.30f, 0.32f, 0.5f)
        floors.add(FloorSurface(stairX0 - 0.1f, stairX1 + 0.1f, stairZEnd, stairZStart, 0.10f, f2Y, slopeAxis = "Z_NEG"))

        // === SECOND FLOOR SLAB (leaves stairwell opening on east side) ===
        wood.addBox(ox - 1.35f, f2Y - 0.12f, oz, 11.1f, 0.24f, hd * 2f - 0.2f, 0.52f, 0.36f, 0.22f, 0.38f)
        floors.add(FloorSurface(minX + 0.1f, stairX0, minZ + 0.1f, maxZ - 0.1f, f2Y))
        // Upper landing behind stairs
        wood.addBox((stairX0 + maxX) * 0.5f, f2Y - 0.12f, (minZ + stairZEnd) * 0.5f, maxX - stairX0, 0.24f, stairZEnd - minZ, 0.52f, 0.36f, 0.22f, 0.38f)
        floors.add(FloorSurface(stairX0, maxX - 0.1f, minZ + 0.1f, stairZEnd + 0.1f, f2Y))

        // Second-floor exterior walls + windows
        addWall(plaster, minX, maxX, f2Y, roofY, minZ, minZ + wallT, 0.68f, 0.62f, 0.56f)
        addWall(plaster, minX, ox - 3.0f, f2Y, roofY, maxZ - wallT, maxZ, 0.68f, 0.62f, 0.56f)
        addWall(plaster, ox + 3.0f, maxX, f2Y, roofY, maxZ - wallT, maxZ, 0.68f, 0.62f, 0.56f)
        // Balcony opening / waist wall on front of floor 2
        addWall(concrete, ox - 3.0f, ox + 3.0f, f2Y, f2Y + 1.05f, maxZ - wallT, maxZ, 0.52f, 0.50f, 0.48f)
        addWall(plaster, minX, minX + wallT, f2Y, roofY, minZ, maxZ, 0.66f, 0.60f, 0.54f)
        addWall(plaster, maxX - wallT, maxX, f2Y, roofY, minZ, maxZ, 0.66f, 0.60f, 0.54f)

        // Second-floor Bedroom / Office divider with doorway
        addWall(plaster, ox - 0.5f, ox - 0.24f, f2Y, roofY, minZ + wallT, oz + 0.6f, 0.78f, 0.76f, 0.72f)
        doors.add(
            InteractiveDoor(
                id = "${id}_bedroom_door",
                hingeX = ox - 0.37f,
                hingeY = f2Y,
                hingeZ = oz + 0.6f,
                width = 1.5f,
                height = 2.3f,
                closedYawDeg = -90f,
                openDeltaYawDeg = 88f,
                isMetal = false
            )
        )

        // === BEDROOM FURNITURE (Floor 2 West) ===
        wood.addBox(ox - 4.4f, f2Y + 0.30f, oz - 3.2f, 2.1f, 0.46f, 2.6f, 0.42f, 0.28f, 0.16f, 0.6f) // bed frame
        plaster.addBox(ox - 4.4f, f2Y + 0.62f, oz - 3.2f, 1.95f, 0.26f, 2.45f, 0.76f, 0.80f, 0.84f, 0.6f) // mattress
        plaster.addBox(ox - 4.4f, f2Y + 0.80f, oz - 4.1f, 1.45f, 0.18f, 0.55f, 0.92f, 0.92f, 0.94f, 0.6f) // pillows
        wood.addBox(ox - 5.9f, f2Y + 1.05f, oz + 1.4f, 0.75f, 2.0f, 1.85f, 0.46f, 0.30f, 0.18f, 0.5f) // wardrobe

        // === UPSTAIRS OFFICE DESK (Floor 2 Center-East) ===
        wood.addBox(ox + 1.8f, f2Y + 0.78f, oz - 4.3f, 2.1f, 0.10f, 0.95f, 0.48f, 0.32f, 0.20f, 0.6f)
        metal.addBox(ox + 1.8f, f2Y + 1.15f, oz - 4.5f, 0.78f, 0.48f, 0.08f, 0.16f, 0.18f, 0.22f, 0.5f) // monitor

        // Pitched Roof overhang (rendered separately so renderer can softly hide/fade when player is inside)
        roof.addBox(ox, roofY + 0.18f, oz, hw * 2f + 1.2f, 0.34f, hd * 2f + 1.2f, 0.34f, 0.24f, 0.20f, 0.25f)
        roof.addBox(ox, roofY + 0.58f, oz, hw * 2f - 1.2f, 0.48f, hd * 2f - 1.6f, 0.28f, 0.20f, 0.16f, 0.25f)

        // Indoor warm ceiling light fixtures
        emissive.addBox(ox - 3.6f, f1H - 0.12f, oz + 1.5f, 0.55f, 0.10f, 0.55f, 1.0f, 0.88f, 0.62f)
        emissive.addBox(ox + 0.2f, f1H - 0.12f, oz - 2.6f, 0.55f, 0.10f, 0.55f, 1.0f, 0.86f, 0.58f)
        emissive.addBox(ox - 3.4f, roofY - 0.15f, oz - 1.4f, 0.55f, 0.10f, 0.55f, 1.0f, 0.84f, 0.54f)
        lights.add(floatArrayOf(ox - 3.6f, f1H - 0.4f, oz + 1.5f, 1.0f, 0.86f, 0.58f))
        lights.add(floatArrayOf(ox + 0.2f, f1H - 0.4f, oz - 2.6f, 1.0f, 0.84f, 0.54f))
        lights.add(floatArrayOf(ox - 3.4f, roofY - 0.4f, oz - 1.4f, 1.0f, 0.82f, 0.52f))

        // Lootable containers inside rooms
        containers.add(LootableContainer("${id}_fridge", InteriorContainerKind.FRIDGE, ox + 2.5f, 0.10f, oz - 4.1f))
        containers.add(LootableContainer("${id}_wardrobe", InteriorContainerKind.CABINET, ox - 5.1f, f2Y, oz + 1.4f))
        containers.add(LootableContainer("${id}_desk", InteriorContainerKind.DESK, ox + 1.8f, f2Y, oz - 3.4f))

        val rooms = listOf(
            InteriorRoomDef(RoomType.LIVING_ROOM, minX, ox + 1.8f, oz - 1.7f, maxZ, 0.10f),
            InteriorRoomDef(RoomType.KITCHEN, ox - 2.0f, ox + 4.2f, minZ, oz - 0.8f, 0.10f),
            InteriorRoomDef(RoomType.BATHROOM, minX, ox - 2.0f, minZ, oz - 1.7f, 0.10f),
            InteriorRoomDef(RoomType.CORRIDOR, ox + 4.2f, maxX, minZ, maxZ, 0.10f),
            InteriorRoomDef(RoomType.BEDROOM, minX, ox - 0.35f, minZ, maxZ, f2Y),
            InteriorRoomDef(RoomType.OFFICE, ox - 0.35f, maxX, minZ, maxZ, f2Y)
        )

        return EnterableBuildingInstance(
            id = id, zone = zone, minX = minX, maxX = maxX, minZ = minZ, maxZ = maxZ,
            roofY = roofY, rooms = rooms, walls = walls, floors = floors, doors = doors,
            containers = containers, lightPoints = lights
        )
    }

    /** Enterable steel/concrete Warehouse with racks, cargo crates, loading bay & mezzanine office. */
    private fun buildEnterableWarehouse(
        id: String,
        zone: ZoneId,
        ox: Float,
        oz: Float,
        concrete: MeshBuilder,
        brick: MeshBuilder,
        wood: MeshBuilder,
        metal: MeshBuilder,
        plaster: MeshBuilder,
        glass: MeshBuilder,
        emissive: MeshBuilder,
        roof: MeshBuilder
    ): EnterableBuildingInstance {
        val hw = 7.5f
        val hd = 6.5f
        val minX = ox - hw; val maxX = ox + hw
        val minZ = oz - hd; val maxZ = oz + hd
        val wallT = 0.36f
        val h = 5.2f
        val walls = mutableListOf<SolidWallBox>()
        val floors = mutableListOf<FloorSurface>()
        val doors = mutableListOf<InteractiveDoor>()
        val containers = mutableListOf<LootableContainer>()
        val lights = mutableListOf<FloatArray>()

        fun addWall(mb: MeshBuilder, x0: Float, x1: Float, y0: Float, y1: Float, z0: Float, z1: Float, r: Float, g: Float, b: Float) {
            mb.addBox((x0 + x1) * 0.5f, (y0 + y1) * 0.5f, (z0 + z1) * 0.5f, (x1 - x0).coerceAtLeast(0.08f), (y1 - y0).coerceAtLeast(0.08f), (z1 - z0).coerceAtLeast(0.08f), r, g, b, 0.28f)
            walls.add(SolidWallBox(minOf(x0, x1), maxOf(x0, x1), y0, y1, minOf(z0, z1), maxOf(z0, z1)))
        }

        // Warehouse concrete floor
        concrete.addBox(ox, 0.04f, oz, hw * 2f + 0.8f, 0.08f, hd * 2f + 0.8f, 0.38f, 0.40f, 0.41f, 0.24f)
        floors.add(FloorSurface(minX, maxX, minZ, maxZ, 0.08f))

        // Exterior corrugated metal walls with wide front security door
        addWall(metal, minX, ox - 1.5f, 0f, h, maxZ - wallT, maxZ, 0.36f, 0.40f, 0.44f)
        addWall(metal, ox + 1.5f, maxX, 0f, h, maxZ - wallT, maxZ, 0.36f, 0.40f, 0.44f)
        metal.addBox(ox, 4.1f, maxZ - wallT * 0.5f, 3.2f, 2.2f, wallT, 0.42f, 0.38f, 0.24f, 0.35f)
        addWall(metal, minX, maxX, 0f, h, minZ, minZ + wallT, 0.34f, 0.38f, 0.42f)
        addWall(metal, minX, minX + wallT, 0f, h, minZ, maxZ, 0.35f, 0.39f, 0.43f)
        addWall(metal, maxX - wallT, maxX, 0f, h, minZ, maxZ, 0.35f, 0.39f, 0.43f)

        // Interactive metal security door
        doors.add(
            InteractiveDoor(
                id = "${id}_bay_door",
                hingeX = ox - 1.44f,
                hingeY = 0.08f,
                hingeZ = maxZ - 0.18f,
                width = 2.88f,
                height = 2.95f,
                closedYawDeg = 0f,
                openDeltaYawDeg = 95f,
                isMetal = true
            )
        )

        // Steel pallet racks & wooden crates inside warehouse
        for (rx in listOf(ox - 4.8f, ox + 4.8f)) {
            metal.addBox(rx, 1.5f, oz - 2.6f, 1.4f, 3.0f, 4.0f, 0.34f, 0.38f, 0.40f, 0.35f)
            walls.add(SolidWallBox(rx - 0.7f, rx + 0.7f, 0f, 3.0f, oz - 4.6f, oz - 0.6f))
            wood.addBox(rx, 0.58f, oz - 2.6f, 1.25f, 1.0f, 1.25f, 0.56f, 0.40f, 0.24f, 0.55f)
            wood.addBox(rx, 1.80f, oz - 1.8f, 1.20f, 0.95f, 1.20f, 0.50f, 0.34f, 0.20f, 0.55f)
        }
        // Corner office partition + desk
        addWall(plaster, ox - 1.8f, ox + 1.8f, 0f, 2.8f, oz - 3.6f, oz - 3.35f, 0.64f, 0.66f, 0.68f)
        glass.addBox(ox, 1.9f, oz - 3.33f, 2.6f, 1.1f, 0.05f, 0.55f, 0.72f, 0.80f, 0.5f)
        wood.addBox(ox, 0.78f, oz - 4.9f, 2.2f, 0.10f, 1.0f, 0.48f, 0.32f, 0.18f, 0.55f)

        // Warehouse overhead roof & industrial sodium lamps
        roof.addBox(ox, h + 0.20f, oz, hw * 2f + 1.0f, 0.36f, hd * 2f + 1.0f, 0.26f, 0.28f, 0.30f, 0.22f)
        emissive.addBox(ox - 2.6f, h - 0.16f, oz, 0.95f, 0.12f, 0.36f, 1.0f, 0.86f, 0.52f)
        emissive.addBox(ox + 2.6f, h - 0.16f, oz, 0.95f, 0.12f, 0.36f, 1.0f, 0.86f, 0.52f)
        lights.add(floatArrayOf(ox, h - 0.5f, oz, 1.0f, 0.84f, 0.48f))

        containers.add(LootableContainer("${id}_crate1", InteriorContainerKind.CRATE, ox - 3.2f, 0.08f, oz + 2.8f))
        containers.add(LootableContainer("${id}_locker", InteriorContainerKind.LOCKER, ox + 3.2f, 0.08f, oz + 2.8f))

        val rooms = listOf(
            InteriorRoomDef(RoomType.WAREHOUSE, minX, maxX, minZ, maxZ, 0.08f),
            InteriorRoomDef(RoomType.OFFICE, ox - 2.0f, ox + 2.0f, minZ, oz - 3.35f, 0.08f)
        )

        return EnterableBuildingInstance(
            id = id, zone = zone, minX = minX, maxX = maxX, minZ = minZ, maxZ = maxZ,
            roofY = h, rooms = rooms, walls = walls, floors = floors, doors = doors,
            containers = containers, lightPoints = lights
        )
    }

    /** Single-story enterable clinic / command office with reception desk, corridor & lockers. */
    private fun buildCommandOffice(
        id: String,
        zone: ZoneId,
        ox: Float,
        oz: Float,
        concrete: MeshBuilder,
        brick: MeshBuilder,
        wood: MeshBuilder,
        metal: MeshBuilder,
        plaster: MeshBuilder,
        glass: MeshBuilder,
        emissive: MeshBuilder,
        roof: MeshBuilder
    ): EnterableBuildingInstance {
        val hw = 6.0f
        val hd = 5.2f
        val minX = ox - hw; val maxX = ox + hw
        val minZ = oz - hd; val maxZ = oz + hd
        val wallT = 0.32f
        val h = 3.6f
        val walls = mutableListOf<SolidWallBox>()
        val floors = mutableListOf<FloorSurface>()
        val doors = mutableListOf<InteractiveDoor>()
        val containers = mutableListOf<LootableContainer>()
        val lights = mutableListOf<FloatArray>()

        fun addWall(mb: MeshBuilder, x0: Float, x1: Float, y0: Float, y1: Float, z0: Float, z1: Float, r: Float, g: Float, b: Float) {
            mb.addBox((x0 + x1) * 0.5f, (y0 + y1) * 0.5f, (z0 + z1) * 0.5f, (x1 - x0).coerceAtLeast(0.08f), (y1 - y0).coerceAtLeast(0.08f), (z1 - z0).coerceAtLeast(0.08f), r, g, b, 0.34f)
            walls.add(SolidWallBox(minOf(x0, x1), maxOf(x0, x1), y0, y1, minOf(z0, z1), maxOf(z0, z1)))
        }

        concrete.addBox(ox, 0.04f, oz, hw * 2f + 0.5f, 0.08f, hd * 2f + 0.5f, 0.60f, 0.62f, 0.62f, 0.35f)
        floors.add(FloorSurface(minX, maxX, minZ, maxZ, 0.08f))

        addWall(concrete, minX, ox - 1.0f, 0f, h, maxZ - wallT, maxZ, 0.68f, 0.68f, 0.66f)
        addWall(concrete, ox + 1.0f, maxX, 0f, h, maxZ - wallT, maxZ, 0.68f, 0.68f, 0.66f)
        concrete.addBox(ox, 3.0f, maxZ - wallT * 0.5f, 2.2f, 1.2f, wallT, 0.62f, 0.64f, 0.64f, 0.34f)
        glass.addBox(ox - 3.4f, 1.85f, maxZ + 0.02f, 2.2f, 1.3f, 0.06f, 0.58f, 0.78f, 0.88f, 0.5f)
        glass.addBox(ox + 3.4f, 1.85f, maxZ + 0.02f, 2.2f, 1.3f, 0.06f, 0.58f, 0.78f, 0.88f, 0.5f)
        addWall(concrete, minX, maxX, 0f, h, minZ, minZ + wallT, 0.66f, 0.66f, 0.64f)
        addWall(concrete, minX, minX + wallT, 0f, h, minZ, maxZ, 0.66f, 0.66f, 0.64f)
        addWall(concrete, maxX - wallT, maxX, 0f, h, minZ, maxZ, 0.66f, 0.66f, 0.64f)

        doors.add(
            InteractiveDoor(
                id = "${id}_main_door",
                hingeX = ox - 0.96f,
                hingeY = 0.08f,
                hingeZ = maxZ - 0.16f,
                width = 1.92f,
                height = 2.40f,
                closedYawDeg = 0f,
                openDeltaYawDeg = 92f,
                isMetal = true
            )
        )

        // Reception counter + medical/command monitors + exam cot
        wood.addBox(ox - 2.6f, 0.58f, oz + 0.5f, 2.8f, 1.0f, 0.76f, 0.58f, 0.44f, 0.30f, 0.5f)
        metal.addBox(ox - 2.6f, 1.34f, oz + 0.45f, 0.72f, 0.46f, 0.08f, 0.14f, 0.18f, 0.22f, 0.5f)
        metal.addBox(ox + 3.2f, 0.48f, oz - 2.4f, 1.3f, 0.65f, 2.4f, 0.78f, 0.82f, 0.84f, 0.5f)
        plaster.addBox(ox + 3.2f, 0.88f, oz - 2.4f, 1.2f, 0.18f, 2.3f, 0.90f, 0.92f, 0.94f, 0.5f)
        brick.addBox(ox - 4.4f, 1.05f, oz - 3.6f, 1.2f, 2.0f, 0.9f, 0.48f, 0.52f, 0.54f, 0.45f)

        roof.addBox(ox, h + 0.18f, oz, hw * 2f + 0.9f, 0.32f, hd * 2f + 0.9f, 0.32f, 0.34f, 0.36f, 0.25f)
        emissive.addBox(ox, h - 0.14f, oz, 1.2f, 0.10f, 0.32f, 0.90f, 0.96f, 1.0f)
        lights.add(floatArrayOf(ox, h - 0.4f, oz, 0.88f, 0.94f, 1.0f))

        containers.add(LootableContainer("${id}_locker", InteriorContainerKind.LOCKER, ox - 3.2f, 0.08f, oz - 3.4f))
        containers.add(LootableContainer("${id}_desk", InteriorContainerKind.DESK, ox + 1.8f, 0.08f, oz + 1.2f))

        return EnterableBuildingInstance(
            id = id, zone = zone, minX = minX, maxX = maxX, minZ = minZ, maxZ = maxZ,
            roofY = h,
            rooms = listOf(InteriorRoomDef(RoomType.OFFICE, minX, maxX, minZ, maxZ, 0.08f)),
            walls = walls, floors = floors, doors = doors, containers = containers, lightPoints = lights
        )
    }
}
