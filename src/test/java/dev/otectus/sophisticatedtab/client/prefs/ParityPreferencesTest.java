package dev.otectus.sophisticatedtab.client.prefs;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

class ParityPreferencesTest {
    private static final UUID PLAYER = new UUID(0, 1);
    private static final UUID A = new UUID(0, 2);
    private static final UUID B = new UUID(0, 3);
    private static final UUID C = new UUID(0, 4);

    @Test void forgeV3PreferencesRoundTripWithoutChangingIdentityOrChoices() {
        ScopeKey scope = ScopeKey.singleplayer("World: one/世界", PLAYER);
        PreferenceRepository original = new PreferenceRepository();
        original.reorderVisible(scope, C, 0, List.of(A, B, C));
        original.hide(scope, B);
        original.setSettingsTabHidden(true);
        String json = PreferencesCodec.serialize(original.snapshot());
        var loaded = PreferencesCodec.parse(json);
        assertEquals(PreferencesCodec.Status.OK, loaded.status());
        PreferenceRepository restored = new PreferenceRepository();
        restored.load(loaded.state(), false);
        assertEquals(List.of(C, A, B), restored.profileFor(scope).order());
        assertEquals(Set.of(B), restored.profileFor(scope).hidden());
        assertTrue(restored.isSettingsTabHidden());
        assertEquals(json, PreferencesCodec.serialize(restored.snapshot()));
        assertEquals(scope.identity(), ScopeKey.decodeIdentity(scope.toStorageKey()).orElseThrow());
    }

    @Test void forgeV2MigratesOnlyTheMatchingWorldAndRetainsLegacy() {
        ScopeKey scope = ScopeKey.singleplayer("Old World", PLAYER);
        String json = "{\"version\":2,\"profiles\":{\"" + scope.toLegacyV2StorageKey()
                + "\":{\"orderedBackpacks\":[\"" + A + "\"],\"hiddenBackpacks\":[\"" + B + "\"]}}}";
        var parsed = PreferencesCodec.parse(json);
        PreferenceRepository repo = new PreferenceRepository();
        repo.load(parsed.state(), true);
        assertTrue(repo.profileFor(ScopeKey.singleplayer("Other World", PLAYER)).isEmpty());
        assertEquals(List.of(A), repo.profileFor(scope).order());
        assertEquals(Set.of(B), repo.profileFor(scope).hidden());
        assertFalse(repo.snapshot().legacyProfiles().isEmpty());
        assertTrue(repo.consumeMigrationBackupRequest());
    }

    @Test void profilesStaySeparateAcrossPlayersWorldsAndNonDefaultPorts() {
        PreferenceRepository repo = new PreferenceRepository();
        ScopeKey scope = ScopeKey.multiplayer("Example.COM:25565", PLAYER);
        repo.hide(scope, A);
        assertTrue(repo.profileFor(ScopeKey.multiplayer("example.com", PLAYER)).isHidden(A));
        assertFalse(repo.profileFor(ScopeKey.multiplayer("example.com:25566", PLAYER)).isHidden(A));
        assertFalse(repo.profileFor(ScopeKey.multiplayer("example.com", B)).isHidden(A));
        assertNotEquals(ScopeKey.singleplayer("a/b", PLAYER).toStorageKey(),
                ScopeKey.singleplayer("a_b", PLAYER).toStorageKey());
        assertFalse(repo.hide(ScopeKey.UNKNOWN, A));
    }

    @Test void futureSchemaIsReadOnly() {
        var outcome = PreferencesCodec.parse("{\"version\":999,\"settingsTabHidden\":true}");
        PreferenceRepository repo = new PreferenceRepository();
        repo.load(outcome.state(), true);
        long revision = repo.revision();
        assertTrue(repo.isReadOnly());
        assertFalse(repo.setSettingsTabHidden(false));
        assertFalse(repo.hide(ScopeKey.singleplayer("world", PLAYER), A));
        assertEquals(revision, repo.revision());
    }

    @ParameterizedTest @ValueSource(strings = {"", "{", "[]", "null", "42", "{\"version\":\"bad\"}", "{\"profiles\":42}", "{\"version\":1.2}"})
    void malformedFilesNeverCrashStartup(String json) {
        assertNotNull(assertDoesNotThrow(() -> PreferencesCodec.parse(json)).state());
    }

    @Test void resetAndCleanUnusedPreserveIndependentChoices() {
        PreferenceProfile profile = PreferenceProfile.of(List.of(C, A, B), Set.of(B, C), "world");
        assertEquals(Set.of(B, C), profile.resetOrder().hidden());
        assertEquals(List.of(C, A, B), profile.resetHidden().order());
        PreferenceProfile clean = profile.retainOnly(Set.of(A, B));
        assertEquals(List.of(A, B), clean.order());
        assertEquals(Set.of(B), clean.hidden());
        assertEquals(List.of(C, A, B), profile.order());
    }

    @Test void unidentifiedEntriesAndDuplicatesCannotCorruptPersistentOrder() {
        PreferenceProfile profile = PreferenceProfile.of(Arrays.asList(A, null, A, B), Arrays.asList(null, C), "");
        assertEquals(List.of(A, B), profile.order());
        assertEquals(Set.of(C), profile.hidden());
        assertSame(profile, profile.hide(null));
        assertThrows(UnsupportedOperationException.class, () -> profile.order().add(C));
    }
}
