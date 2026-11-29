# 🟩 New Trials

New Trials brings content from the latest versions back to Minecraft 1.20.1. Players can now enjoy new blocks, items, mobs, and structures without having to update the game. 

***

📦 CurseForge: [[Here]](https://www.curseforge.com/minecraft/mc-mods/ntrials)

📦 Modrinth: [[Here]](https://modrinth.com/mod/ntrials)

🟠 GitHub Issue: [[Here]](https://github.com/MaxTechnik3796/ntrials/issues)

💬 Discord: [[Here]](https://discord.gg/mjVprFtWTk)

***

**✨ Features**

*   Copper & Tuff blocks (Copper Doors, Trapdoors, Grates, Bulbs & Tuff variants)
*   Breeze & Bogged mobs
*   Mace with Density, Breach & Wind Burst enchantments
*   Ominous Bottles (levels I–V) 
*   Potions (Infested, Oozing, Weaving, Wind Charged)
*   Pottery Sherds (Flow, Guster & Scrape)
*   Armor Trims & Banner Patterns
*   Cartographer map functionality
*   Trial Chambers:
    *   Trial Spawners & Ominous Trials
    *   Normal, Ominous & Boss Vaults
    *   Breeze Boss
    *   Larger and expanded structure

All mechanics and behavior are preserved as close to vanilla Minecraft as possible.

***

**🧩 Modding & Custom Integration**

You can create your own mod that uses our:

*   spawner systems
*   vaults
*   custom loot tables

**🏷️ Tagging Functions**

*   **Key:** `{vault_tag:"KEY_TAG"}`
*   **Vault:** `{BlockEntityTag:{vault_tag:"KEY_TAG",loot_table:"LOOT_TABLE"}}`
    *   Optional tags: `display_loot_table`, `key_item`, `detection_range`
*   **Trial Spawner:** `{BlockEntityTag:{spawn_entity:"minecraft:zombie",loot_table:"LOOT_TABLE",ominous_loot_table:"LOOT_TABLE",reward_tag:"KEY_TAG"}}`
    *   Optional tags: `ominous_equipment`, `mobs_per_wave`, `total_mobs`, `mobs_per_player`, `total_per_player`, `cooldown_ticks`, `detection_range`, `spawn_range`, `requires_key`, `key_item`, `key_tag`
*   **Boss Spawner:** `{BlockEntityTag:{spawn_entity:"ntrials:breeze_boss",key_tag:"KEY_TAG",loot_table:"LOOT_TABLE",reward_tag:"KEY_TAG"}}`
    *   Optional boss tags: `boss_hp`, `hp_per_player`, `once_per_player` (plus all Trial Spawner tags above)

***

**📌 Notes**

*   This mod is not just a simple vanilla backport
*   It adds additional content, extensions, and customization options
*   Suitable for players, modpacks, and mod developers