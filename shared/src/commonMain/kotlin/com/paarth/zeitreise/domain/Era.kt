package com.paarth.zeitreise.domain

/** The broad stretch of history a year belongs to, shown under the year in Time Travel. */
public enum class Era {
    /** Before the end of the last ice age, when everyone lived by hunting and gathering. */
    OldStoneAge,

    /** From the first farms to the first cities. */
    FirstFarmers,

    /** The first cities, writing and bronze tools. */
    BronzeAge,

    /** Greece, Rome, Persia, the Han and the other classical empires. */
    Antiquity,

    /** From the fall of Rome in the west to the voyages of 1492. */
    MiddleAges,

    /** From 1492, when ocean voyages joined the continents. */
    AgeOfDiscovery,

    /** Revolutions, factories and railways. */
    Revolutions,

    /** The First and Second World Wars. */
    WorldWars,

    /** The Cold War between East and West. */
    ColdWar,

    /** The world after the Cold War. */
    Modern,
}

/** The year each era after the first begins, oldest first. Years BC are negative. */
private val ERA_STARTS: List<Pair<Int, Era>> = listOf(
    -10_000 to Era.FirstFarmers,
    -3_000 to Era.BronzeAge,
    -1_200 to Era.Antiquity,
    500 to Era.MiddleAges,
    1_492 to Era.AgeOfDiscovery,
    1_760 to Era.Revolutions,
    1_914 to Era.WorldWars,
    1_946 to Era.ColdWar,
    1_991 to Era.Modern,
)

/** The [Era] that [year] belongs to. Years BC are negative. */
public fun eraOf(year: Int): Era = ERA_STARTS.lastOrNull { (start, _) -> year >= start }?.second ?: Era.OldStoneAge
