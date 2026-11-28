package com.projectrebirth.gametest;

import java.util.HashSet;
import java.util.Set;

import com.projectrebirth.ProjectRebirth;
import com.projectrebirth.codex.CodexArchive;
import com.projectrebirth.codex.CodexBook;
import com.projectrebirth.codex.CodexRegistry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PlanTests.WASTELAND)
@PrefixGameTestTemplate(false)
public final class ArchiveGameTests {
    @GameTest(template = "floor_9x9")
    public static void archiveShowsOnlyDiscoveredDocuments(GameTestHelper helper) {
        var player = helper.makeMockServerPlayerInLevel();
        player.setData(CodexRegistry.ARCHIVE, 0);
        helper.assertTrue(CodexBook.categoriesForArchive(0).stream().noneMatch(group -> group.id().equals("archive")), "Archive starts hidden");
        helper.assertTrue(CodexArchive.unlock(player, "archive_circuit"), "A document unlocks its record");
        helper.assertFalse(CodexArchive.unlock(player, "archive_circuit"), "A second copy changes nothing");
        helper.assertFalse(CodexArchive.unlock(player, "welcome"), "Only archives are unlockable");
        var archive = CodexBook.categoriesForArchive(player.getData(CodexRegistry.ARCHIVE)).stream()
                .filter(group -> group.id().equals("archive")).findFirst().orElseThrow();
        helper.assertTrue(archive.entries().size() == 1 && archive.entries().getFirst().id().equals("archive_circuit"), "Only the discovered document is visible");
        helper.assertTrue(CodexArchive.DOCUMENTS.stream().allMatch(id -> CodexBook.entries().containsKey(id)
                && BuiltInRegistries.ITEM.containsKey(ProjectRebirth.id(id))), "All archive items and pages exist");
        helper.succeed();
    }

    @GameTest(template = "floor_9x9")
    public static void archiveNotesAreAvailableInRuinsAndNodes(GameTestHelper helper) {
        var level = helper.getLevel();
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN,
                Vec3.atCenterOf(helper.absolutePos(new BlockPos(4, 3, 4)))).create(LootContextParamSets.CHEST);
        Set<String> recovered = new HashSet<>();
        for (String source : Set.of("science_complex", "abandoned_lab", "comm_station", "military_base", "ruined_reactor",
                "contamination_zone", "defensive_outpost", "abandoned_factory", "industrial_ruins", "mind_archive")) {
            ResourceKey<LootTable> key = ResourceKey.create(Registries.LOOT_TABLE, ProjectRebirth.id("chests/" + source));
            LootTable table = level.getServer().reloadableRegistries().getLootTable(key);
            for (int seed = 1; seed < 96; seed++) {
                for (var stack : table.getRandomItems(params, seed * 5381L)) {
                    recovered.add(BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath());
                }
            }
        }
        helper.assertTrue(recovered.containsAll(CodexArchive.DOCUMENTS), "Every archive entry is recoverable from chest loot");
        helper.succeed();
    }
}
