package com.safemode.safekeepingforxc2.ui.theme

import androidx.annotation.DrawableRes
import com.safemode.safekeepingforxc2.R

/**
 * The game's own icons. `tools/data-generator/icons.py` saves the pictures and gives each entry its [id].
 *
 * [isArt] marks a finished picture, which keeps its own colors. The rest are plain white shapes that take the
 * color of the text beside them.
 */
enum class GameIcon(@param:DrawableRes val drawable: Int, val isArt: Boolean = false) {
    ACC_BELT(R.drawable.icon_acc_belt),
    ACC_CHOKER(R.drawable.icon_acc_choker),
    ACC_CUBE(R.drawable.icon_acc_cube),
    ACC_GLOVES(R.drawable.icon_acc_gloves),
    ACC_HAT(R.drawable.icon_acc_hat),
    ACC_JEWELRY(R.drawable.icon_acc_jewelry),
    ACC_MEDAL(R.drawable.icon_acc_medal),
    ACC_OTHER(R.drawable.icon_acc_other),
    ACC_SHOES(R.drawable.icon_acc_shoes),
    ACC_VEST(R.drawable.icon_acc_vest),
    COL_ENEMY_DROP(R.drawable.icon_col_enemy_drop),
    COL_FISH(R.drawable.icon_col_fish),
    COL_FLOWER(R.drawable.icon_col_flower),
    COL_INSECT(R.drawable.icon_col_insect),
    COL_MECHANICAL(R.drawable.icon_col_mechanical),
    COL_ORE(R.drawable.icon_col_ore),
    COL_TREE(R.drawable.icon_col_tree),
    COL_VEGETABLE(R.drawable.icon_col_vegetable),
    ENEMY(R.drawable.icon_enemy),
    ITEM_AUX_CORE(R.drawable.icon_item_aux_core),
    ITEM_BOOSTER(R.drawable.icon_item_booster),
    ITEM_CORE_CHIP(R.drawable.icon_item_core_chip),
    ITEM_CORE_CRYSTAL(R.drawable.icon_item_core_crystal),
    ITEM_CYLINDER(R.drawable.icon_item_cylinder),
    ITEM_INFO_ITEM(R.drawable.icon_item_info_item),
    ITEM_KEY(R.drawable.icon_item_key),
    ITEM_TREASURE(R.drawable.icon_item_treasure),
    ITEM_UNREFINED_AUX_CORE(R.drawable.icon_item_unrefined_aux_core),
    POINT_ACTION(R.drawable.icon_point_action, isArt = true),
    POINT_CAMP(R.drawable.icon_point_camp, isArt = true),
    POINT_CLIMB(R.drawable.icon_point_climb, isArt = true),
    POINT_COLLECTION(R.drawable.icon_point_collection, isArt = true),
    POINT_DOOR(R.drawable.icon_point_door, isArt = true),
    POINT_ELEVATOR(R.drawable.icon_point_elevator, isArt = true),
    POINT_EXCHANGE(R.drawable.icon_point_exchange),
    POINT_HEART(R.drawable.icon_point_heart, isArt = true),
    POINT_INN(R.drawable.icon_point_inn),
    POINT_INTEREST(R.drawable.icon_point_interest, isArt = true),
    POINT_LOCATION(R.drawable.icon_point_location, isArt = true),
    POINT_OBJECTIVE(R.drawable.icon_point_objective, isArt = true),
    POINT_QUEST(R.drawable.icon_point_quest, isArt = true),
    POINT_REFINERY(R.drawable.icon_point_refinery),
    POINT_SALVAGE(R.drawable.icon_point_salvage, isArt = true),
    POINT_SECRET(R.drawable.icon_point_secret, isArt = true),
    POINT_SHOP(R.drawable.icon_point_shop, isArt = true),
    POINT_TOMBSTONE(R.drawable.icon_point_tombstone, isArt = true),
    POINT_TRAVEL(R.drawable.icon_point_travel, isArt = true),
    POUCH_ART(R.drawable.icon_pouch_art),
    POUCH_BOARD_GAMES(R.drawable.icon_pouch_board_games),
    POUCH_COSMETICS(R.drawable.icon_pouch_cosmetics),
    POUCH_DESSERTS(R.drawable.icon_pouch_desserts),
    POUCH_DRINKS(R.drawable.icon_pouch_drinks),
    POUCH_INSTRUMENTS(R.drawable.icon_pouch_instruments),
    POUCH_LITERATURE(R.drawable.icon_pouch_literature),
    POUCH_MEAT(R.drawable.icon_pouch_meat),
    POUCH_SEAFOOD(R.drawable.icon_pouch_seafood),
    POUCH_STAPLE_FOODS(R.drawable.icon_pouch_staple_foods),
    POUCH_TEXTILES(R.drawable.icon_pouch_textiles),
    POUCH_VEGETABLES(R.drawable.icon_pouch_vegetables),
    WEAPON_AEGIS_SWORD(R.drawable.icon_weapon_aegis_sword, isArt = true),
    WEAPON_BIG_BANG_EDGE(R.drawable.icon_weapon_big_bang_edge, isArt = true),
    WEAPON_BITBALL(R.drawable.icon_weapon_bitball, isArt = true),
    WEAPON_BRILLIANT_TWINBLADES(R.drawable.icon_weapon_brilliant_twinblades, isArt = true),
    WEAPON_BROADSWORD(R.drawable.icon_weapon_broadsword, isArt = true),
    WEAPON_BUNNIE(R.drawable.icon_weapon_bunnie, isArt = true),
    WEAPON_CALAMITY_SCYTHE(R.drawable.icon_weapon_calamity_scythe, isArt = true),
    WEAPON_CATALYST_SCIMITAR(R.drawable.icon_weapon_catalyst_scimitar, isArt = true),
    WEAPON_CHROMA_KATANA(R.drawable.icon_weapon_chroma_katana, isArt = true),
    WEAPON_COBRA_BARDICHE(R.drawable.icon_weapon_cobra_bardiche, isArt = true),
    WEAPON_DECIMATION_CANNON(R.drawable.icon_weapon_decimation_cannon, isArt = true),
    WEAPON_DRILL_SHIELD(R.drawable.icon_weapon_drill_shield, isArt = true),
    WEAPON_DUAL_SCYTHES(R.drawable.icon_weapon_dual_scythes, isArt = true),
    WEAPON_DUAL_SWORDS(R.drawable.icon_weapon_dual_swords, isArt = true),
    WEAPON_ETHER_CANNON(R.drawable.icon_weapon_ether_cannon, isArt = true),
    WEAPON_GREATAXE(R.drawable.icon_weapon_greataxe, isArt = true),
    WEAPON_INFINITY_FANS(R.drawable.icon_weapon_infinity_fans, isArt = true),
    WEAPON_KNIVES(R.drawable.icon_weapon_knives, isArt = true),
    WEAPON_KNUCKLE_CLAWS(R.drawable.icon_weapon_knuckle_claws, isArt = true),
    WEAPON_MECH_ARMS(R.drawable.icon_weapon_mech_arms, isArt = true),
    WEAPON_MEGALANCE(R.drawable.icon_weapon_megalance, isArt = true),
    WEAPON_MONADO(R.drawable.icon_weapon_monado, isArt = true),
    WEAPON_NODACHI(R.drawable.icon_weapon_nodachi, isArt = true),
    WEAPON_ROCKRENDING_GAUNTLETS(R.drawable.icon_weapon_rockrending_gauntlets, isArt = true),
    WEAPON_SHIELD_HAMMER(R.drawable.icon_weapon_shield_hammer, isArt = true),
    WEAPON_SWORD_TONFA(R.drawable.icon_weapon_sword_tonfa, isArt = true),
    WEAPON_TWIN_RINGS(R.drawable.icon_weapon_twin_rings, isArt = true),
    WEAPON_UCHIGATANA(R.drawable.icon_weapon_uchigatana, isArt = true),
    WEAPON_VARIABLE_SABER(R.drawable.icon_weapon_variable_saber, isArt = true),
    WEAPON_WHIPSWORDS(R.drawable.icon_weapon_whipswords, isArt = true);

    val id: String get() = name.lowercase()

    companion object {
        private val byId = entries.associateBy { it.id }

        /** Null for an entry without an icon, such as a Blade whose weapon has none. */
        fun of(id: String?): GameIcon? = id?.let(byId::get)

        fun ofWeapon(name: String): GameIcon? = of("weapon_" + name.lowercase().replace(' ', '_'))
    }
}
