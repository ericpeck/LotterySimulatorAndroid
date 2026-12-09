package com.lotterysimulator.engine

import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * 3D spherical glass drum physics in logical pixels.
 * White machine: radius 88, ball radius 11 × 1.33, 14 balls (reduced from 20 for uncrowded 3D depth).
 * Bonus machine: radius 60, ball radius 10 × 1.33, 7 balls (reduced from 10 for uncrowded 3D depth).
 *
 * Coordinate frame: sphere center at (radius, radius, 0).
 * z ∈ [-limit, +limit] where negative z is toward the back glass and positive z is toward the viewer.
 *
 * Visual drum state is strictly cosmetic: winning numbers are drawn independently from the full
 * game range via [RandomDrawSource] before [refill] populates the visible balls.
 */
class DrumBall(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var rot: Float,
    var n: Int,
    var tx: Float,
    var ty: Float,
    var trot: Float,
    var z: Float = 0f,
    var vz: Float = 0f,
    var tz: Float = 0f,
)

class DrumSim(
    val radius: Float,
    val ballRadius: Float,
    val capacity: Int,
    private val random: Random,
) {
    val balls = ArrayList<DrumBall>(capacity)
    var mixing: Boolean = false
        private set
    var resting: Boolean = true
        private set
    private var settle: Int = 0

    fun step(): Boolean {
        val scale = radius / 75f
        val limit = radius - ballRadius - 1f
        if (mixing) {
            for (ball in balls) {
                ball.vy += GRAVITY * scale
                // Bottom air jets lift balls and circulate them across both X and front-to-back Z.
                if (ball.y > radius * 1.10f && random.nextFloat() < 0.54f) {
                    ball.vy -= (JET_LIFT_BASE + random.nextFloat() * JET_LIFT_SPAN) * scale
                    ball.vx += (random.nextFloat() - 0.5f) * JET_SIDEWAYS * scale
                    ball.vz += (random.nextFloat() - 0.5f) * JET_DEPTH * scale
                }
                // Gentle 3D orbital swirl around the vertical axis so balls orbit front-to-back.
                val dx = ball.x - radius
                val dz = ball.z
                val horiz = sqrt(dx * dx + dz * dz)
                if (horiz > 1f) {
                    val swirl = ORBIT_SWIRL * scale
                    ball.vx += (-dz / horiz) * swirl
                    ball.vz += (dx / horiz) * swirl
                }
                ball.vx *= 0.992f
                ball.vy *= 0.992f
                ball.vz *= 0.992f
                val speed = sqrt(ball.vx * ball.vx + ball.vy * ball.vy + ball.vz * ball.vz)
                val cap = SPEED_CAP * scale
                if (speed > cap) {
                    val ratio = cap / speed
                    ball.vx *= ratio
                    ball.vy *= ratio
                    ball.vz *= ratio
                }
                ball.x += ball.vx
                ball.y += ball.vy
                ball.z += ball.vz
                ball.rot += ball.vx * 5.0f + ball.vz * 1.5f
                bounce3D(ball, radius, limit)
            }
            resolveBallCollisions3D(balls, ballRadius, radius, limit)
            return true
        }
        if (resting) return false
        settle += 1
        val blend = (settle / 22f).coerceAtMost(1f)
        var moving = false
        val damp = 0.97f - 0.2f * blend
        for (ball in balls) {
            ball.vy += GRAVITY * scale * (1f - blend)
            ball.vx += (ball.tx - ball.x) * 0.05f * blend
            ball.vy += (ball.ty - ball.y) * 0.05f * blend
            ball.vz += (ball.tz - ball.z) * 0.05f * blend
            ball.vx *= damp
            ball.vy *= damp
            ball.vz *= damp
            ball.x += ball.vx
            ball.y += ball.vy
            ball.z += ball.vz
            ball.rot += ball.vx * 5f * (1f - blend) + (ball.trot - ball.rot) * 0.08f * blend
            if (blend < 1f) bounce3D(ball, radius, limit + 2f)
            if (abs(ball.tx - ball.x) > 0.3f ||
                abs(ball.ty - ball.y) > 0.3f ||
                abs(ball.tz - ball.z) > 0.3f ||
                abs(ball.vx) + abs(ball.vy) + abs(ball.vz) > 0.1f
            ) {
                moving = true
            }
        }
        if (!moving && settle > 22) {
            for (ball in balls) {
                ball.x = ball.tx
                ball.y = ball.ty
                ball.z = ball.tz
                ball.rot = ball.trot
                ball.vx = 0f
                ball.vy = 0f
                ball.vz = 0f
            }
            resting = true
        }
        return true
    }

    fun setMixing(on: Boolean) {
        if (mixing == on) return
        mixing = on
        if (on) {
            resting = false
            for (ball in balls) {
                ball.vy -= 1.15f + random.nextFloat() * 3.45f
                ball.vx += (random.nextFloat() - 0.5f) * 3.45f
                ball.vz += (random.nextFloat() - 0.5f) * 3.20f
            }
        } else {
            assignRestingHeap()
        }
    }

    /** Replace the on-screen numbers with a random set that includes [include]. */
    fun refill(numberMax: Int, include: List<Int>) {
        while (balls.size < capacity) {
            balls.add(
                DrumBall(
                    x = radius + (random.nextFloat() - 0.5f) * radius * 0.8f,
                    y = ballRadius + 3f,
                    vx = (random.nextFloat() - 0.5f) * 2.3f,
                    vy = 0f,
                    rot = 0f,
                    n = 0,
                    tx = radius,
                    ty = radius,
                    trot = 0f,
                    z = (random.nextFloat() - 0.5f) * radius * 0.7f,
                    vz = (random.nextFloat() - 0.5f) * 2.0f,
                    tz = 0f,
                ),
            )
        }
        val numbers = shuffledNumbers(capacity, numberMax, include, random)
        for (index in balls.indices) {
            balls[index].n = numbers[index]
        }
        if (!mixing) assignRestingHeap()
    }

    /** Drop the balls into a new 3D heap. Used when a draw finishes without a mix. */
    fun settle() {
        mixing = false
        assignRestingHeap()
    }

    /** Remove the ball with this number so a drawn ball is not left in the tank. */
    fun take(number: Int) {
        var index = balls.indexOfFirst { it.n == number }
        if (index < 0) {
            var best = 0
            var bestDistance = Float.MAX_VALUE
            for (i in balls.indices) {
                val ball = balls[i]
                val dx = ball.x - radius
                val dy = ball.y - 2f * radius
                val distance = sqrt(dx * dx + dy * dy + ball.z * ball.z)
                if (distance < bestDistance) {
                    bestDistance = distance
                    best = i
                }
            }
            index = best
        }
        if (index in balls.indices) balls.removeAt(index)
    }

    private fun assignRestingHeap() {
        val spots = pile3D(balls.size, radius, ballRadius, random.nextInt(5), random)
            .sortedByDescending { it[1] }
            .toMutableList()
        val free = balls.toMutableList()
        for (spot in spots) {
            var nearest = 0
            var best = Float.MAX_VALUE
            for (i in free.indices) {
                val ball = free[i]
                val dx = ball.x - spot[0]
                val dy = ball.y - spot[1]
                val dz = ball.z - spot[2]
                val distance = sqrt(dx * dx + dy * dy + dz * dz)
                if (distance < best) {
                    best = distance
                    nearest = i
                }
            }
            val ball = free.removeAt(nearest)
            ball.tx = spot[0]
            ball.ty = spot[1]
            ball.tz = spot[2]
            ball.trot = random.nextInt(71) - 35f
        }
        settle = 0
        resting = false
    }

    companion object {
        const val WHITE_RADIUS = 88f
        const val WHITE_BALL = 11f * 1.33f
        const val WHITE_COUNT = 14
        const val BONUS_RADIUS = 60f
        const val BONUS_BALL = 10f * 1.33f
        const val BONUS_COUNT = 7

        const val GRAVITY = 0.55f
        const val JET_LIFT_BASE = 1.66f
        const val JET_LIFT_SPAN = 1.13f
        const val JET_SIDEWAYS = 3.05f
        const val JET_DEPTH = 2.85f
        const val ORBIT_SWIRL = 0.055f
        const val SPEED_CAP = 9.25f
        const val WALL_RESTITUTION = 0.70f
        const val BALL_RESTITUTION = 0.75f

        fun settled(radius: Float, ballRadius: Float, capacity: Int, numberMax: Int, random: Random): DrumSim {
            val drum = DrumSim(radius, ballRadius, capacity, random)
            val numbers = shuffledNumbers(capacity, numberMax, emptyList(), random)
            val spots = pile3D(capacity, radius, ballRadius, random.nextInt(5), random)
            for (index in spots.indices) {
                val tilt = random.nextInt(71) - 35f
                val spot = spots[index]
                drum.balls.add(
                    DrumBall(
                        x = spot[0],
                        y = spot[1],
                        vx = 0f,
                        vy = 0f,
                        rot = tilt,
                        n = numbers[index],
                        tx = spot[0],
                        ty = spot[1],
                        trot = tilt,
                        z = spot[2],
                        vz = 0f,
                        tz = spot[2],
                    ),
                )
            }
            drum.resting = true
            return drum
        }
    }
}

private fun bounce3D(ball: DrumBall, radius: Float, limit: Float) {
    val dx = ball.x - radius
    val dy = ball.y - radius
    val dz = ball.z
    val distance = sqrt(dx * dx + dy * dy + dz * dz)
    if (distance > limit && distance > 0f) {
        val nx = dx / distance
        val ny = dy / distance
        val nz = dz / distance
        ball.x = radius + nx * limit
        ball.y = radius + ny * limit
        ball.z = nz * limit
        val outward = ball.vx * nx + ball.vy * ny + ball.vz * nz
        if (outward > 0f) {
            val factor = 1f + DrumSim.WALL_RESTITUTION
            ball.vx -= factor * outward * nx
            ball.vy -= factor * outward * ny
            ball.vz -= factor * outward * nz
            val tangent = -ball.vx * ny + ball.vy * nx
            ball.rot += tangent * 2.0f
        }
    }
}

/**
 * 3D glancing collision response: balls at different depths pass freely around each other;
 * balls meeting in 3D separate cleanly with a slight lateral/depth deflection so they
 * glance and orbit past each other rather than blocking or stacking rigidly.
 */
private fun resolveBallCollisions3D(
    balls: List<DrumBall>,
    ballRadius: Float,
    drumRadius: Float,
    limit: Float,
) {
    val minDist = ballRadius * 2.04f
    for (aIndex in balls.indices) {
        val a = balls[aIndex]
        for (bIndex in aIndex + 1 until balls.size) {
            val b = balls[bIndex]
            val dx = b.x - a.x
            val dy = b.y - a.y
            val dz = b.z - a.z
            val dist = sqrt(dx * dx + dy * dy + dz * dz)
            if (dist < minDist) {
                val nx: Float
                val ny: Float
                val nz: Float
                val overlap: Float
                if (dist > 0.001f) {
                    nx = dx / dist
                    ny = dy / dist
                    nz = dz / dist
                    overlap = (minDist - dist) * 0.5f
                } else {
                    nx = 0.707f
                    ny = 0f
                    nz = 0.707f
                    overlap = ballRadius * 0.5f
                }
                a.x -= nx * overlap
                a.y -= ny * overlap
                a.z -= nz * overlap
                b.x += nx * overlap
                b.y += ny * overlap
                b.z += nz * overlap

                val rvx = b.vx - a.vx
                val rvy = b.vy - a.vy
                val rvz = b.vz - a.vz
                val relNormal = rvx * nx + rvy * ny + rvz * nz
                if (relNormal < 0f) {
                    val impulse = -(1f + DrumSim.BALL_RESTITUTION) * relNormal * 0.5f
                    a.vx -= impulse * nx
                    a.vy -= impulse * ny
                    a.vz -= impulse * nz
                    b.vx += impulse * nx
                    b.vy += impulse * ny
                    b.vz += impulse * nz

                    // Small glancing orbital deflection in the X-Z plane so balls slip around each other.
                    val glance = impulse * 0.24f
                    val gx = -nz
                    val gz = nx
                    val gLen = sqrt(gx * gx + gz * gz)
                    if (gLen > 0.05f) {
                        val ugx = gx / gLen
                        val ugz = gz / gLen
                        a.vx -= ugx * glance
                        a.vz -= ugz * glance
                        b.vx += ugx * glance
                        b.vz += ugz * glance
                    } else {
                        a.vz -= glance
                        b.vz += glance
                    }

                    val relTangent = -rvx * ny + rvy * nx
                    a.rot += relTangent * 1.3f
                    b.rot -= relTangent * 1.3f
                }
            }
        }
    }
    for (ball in balls) {
        bounce3D(ball, drumRadius, limit)
    }
}

private fun pile3D(
    count: Int,
    radius: Float,
    ballRadius: Float,
    variant: Int,
    random: Random,
): List<FloatArray> {
    if (count == 0) return emptyList()
    val limit = radius - ballRadius - 1f
    val spread = if (variant == 4) 0.45f else 1.15f
    val points = Array(count) {
        floatArrayOf(
            radius + (random.nextFloat() - 0.5f) * radius * spread,
            radius * 0.55f + random.nextFloat() * radius * 0.85f,
            (random.nextFloat() - 0.5f) * limit * 1.35f,
        )
    }
    val gravityX = when (variant) {
        1 -> -0.35f
        2 -> 0.35f
        3 -> (random.nextFloat() - 0.5f) * 0.45f
        else -> 0f
    }
    val friction = when (variant) {
        4 -> 0.35f
        3 -> 0.72f
        else -> 1f
    }
    fun relax(fric: Float) {
        val minDist = ballRadius * 2.12f
        for (a in points.indices) {
            for (b in a + 1 until points.size) {
                val p = points[a]
                val q = points[b]
                val dx = q[0] - p[0]
                val dy = q[1] - p[1]
                val dz = q[2] - p[2]
                val distance = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.01f)
                if (distance < minDist) {
                    val push = (minDist - distance) / 2f / distance
                    p[0] -= dx * push * fric
                    p[1] -= dy * push
                    p[2] -= dz * push * fric
                    q[0] += dx * push * fric
                    q[1] += dy * push
                    q[2] += dz * push * fric
                }
            }
        }
        for (point in points) {
            val dx = point[0] - radius
            val dy = point[1] - radius
            val dz = point[2]
            val distance = sqrt(dx * dx + dy * dy + dz * dz)
            if (distance > limit && distance > 0f) {
                point[0] = radius + dx / distance * limit
                point[1] = radius + dy / distance * limit
                point[2] = dz / distance * limit
            }
        }
    }
    repeat(240) {
        for (point in points) {
            point[0] += gravityX
            point[1] += 1.15f
        }
        relax(friction)
        relax(friction)
    }
    repeat(40) { relax(1f) }
    return points.toList()
}

private fun shuffledNumbers(count: Int, numberMax: Int, include: List<Int>, random: Random): IntArray {
    val numbers = ArrayList<Int>(count)
    for (value in include) {
        if (value !in numbers) numbers.add(value)
    }
    while (numbers.size < count) {
        val pick = 1 + random.nextInt(numberMax)
        if (pick !in numbers) numbers.add(pick)
    }
    for (index in numbers.lastIndex downTo 1) {
        val swap = random.nextInt(index + 1)
        val held = numbers[index]
        numbers[index] = numbers[swap]
        numbers[swap] = held
    }
    return numbers.toIntArray()
}
