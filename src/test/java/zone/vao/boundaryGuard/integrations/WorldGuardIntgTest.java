package zone.vao.boundaryGuard.integrations;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldguard.LocalPlayer;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.bukkit.WorldGuardPlugin;
import com.sk89q.worldguard.protection.flags.Flags;
import com.sk89q.worldguard.protection.flags.StateFlag;
import com.sk89q.worldguard.protection.regions.RegionQuery;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Animals;
import org.bukkit.entity.Boat;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.entity.minecart.StorageMinecart;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WorldGuardIntgTest {
  private final World targetWorld = mock(World.class);
  private final Location targetLocation = new Location(targetWorld, 4, 70, 8);
  private final Player player = mock(Player.class);
  private final LocalPlayer local = mock(LocalPlayer.class);
  private final WorldGuard wg = mock(WorldGuard.class, RETURNS_DEEP_STUBS);
  private final RegionQuery query = mock(RegionQuery.class);
  private final com.sk89q.worldedit.world.World world = mock(com.sk89q.worldedit.world.World.class);
  private final com.sk89q.worldedit.util.Location target = mock(com.sk89q.worldedit.util.Location.class);
  private final WorldGuardIntg integration = new WorldGuardIntg();
  private MockedStatic<WorldGuard> worldGuard;
  private MockedStatic<WorldGuardPlugin> plugins;
  private MockedStatic<BukkitAdapter> adapter;

  @BeforeEach
  void setUp() {
    WorldGuardPlugin plugin = mock(WorldGuardPlugin.class);
    when(plugin.wrapPlayer(player)).thenReturn(local);
    when(wg.getPlatform().getRegionContainer().createQuery()).thenReturn(query);
    worldGuard = mockStatic(WorldGuard.class);
    plugins = mockStatic(WorldGuardPlugin.class);
    adapter = mockStatic(BukkitAdapter.class);
    worldGuard.when(WorldGuard::getInstance).thenReturn(wg);
    plugins.when(WorldGuardPlugin::inst).thenReturn(plugin);
    adapter.when(() -> BukkitAdapter.adapt(targetWorld)).thenReturn(world);
    adapter.when(() -> BukkitAdapter.adapt(targetLocation)).thenReturn(target);
  }

  @AfterEach
  void tearDown() {
    adapter.close();
    plugins.close();
    worldGuard.close();
  }

  static Stream<Arguments> entityInteractions() {
    return Stream.of(
        Arguments.of(ItemFrame.class, Flags.INTERACT),
        Arguments.of(Boat.class, Flags.RIDE),
        Arguments.of(StorageMinecart.class, Flags.CHEST_ACCESS));
  }

  @ParameterizedTest
  @MethodSource("entityInteractions")
  void entityInteractionSelectsFlagAndChecksTargetWorld(Class<? extends Entity> type, StateFlag flag) {
    Entity entity = mock(type);
    when(entity.getLocation()).thenReturn(targetLocation);
    assertFalse(integration.canInteract(player, entity));
    verify(query).testBuild(target, local, flag);
    when(query.testBuild(target, local, flag)).thenReturn(true);
    assertTrue(integration.canInteract(player, entity));
    verify(player, never()).getLocation();
    verify(player, never()).getWorld();
  }

  static Stream<Arguments> pvpDecisions() {
    return Stream.of(
        Arguments.of(false, StateFlag.State.ALLOW, false),
        Arguments.of(true, StateFlag.State.DENY, false),
        Arguments.of(true, StateFlag.State.ALLOW, true),
        Arguments.of(true, null, true));
  }

  @ParameterizedTest
  @MethodSource("pvpDecisions")
  void pvpRequiresTargetPermissionAndNoDenialAtAttacker(boolean targetAllowed,
                                                       StateFlag.State attackerState, boolean expected) {
    Player victim = mock(Player.class);
    var attacker = mock(com.sk89q.worldedit.util.Location.class);
    when(victim.getLocation()).thenReturn(targetLocation);
    when(local.getLocation()).thenReturn(attacker);
    when(query.testBuild(target, local, Flags.PVP)).thenReturn(targetAllowed);
    when(query.queryState(attacker, local, Flags.PVP)).thenReturn(attackerState);

    assertEquals(expected, integration.canDamage(player, victim));
    verify(query).testBuild(target, local, Flags.PVP);
    if (targetAllowed) verify(query).queryState(attacker, local, Flags.PVP);
  }

  @Test
  void animalDamageChecksFlagAndBypassInTargetWorld() {
    Animals animal = mock(Animals.class);
    when(animal.getLocation()).thenReturn(targetLocation);
    assertFalse(integration.canDamage(player, animal));
    verify(query).testBuild(target, local, Flags.DAMAGE_ANIMALS);

    when(query.testBuild(target, local, Flags.DAMAGE_ANIMALS)).thenReturn(true, false);
    assertTrue(integration.canDamage(player, animal));
    when(wg.getPlatform().getSessionManager().hasBypass(local, world)).thenReturn(true);
    assertTrue(integration.canDamage(player, animal));
    verify(player, never()).getWorld();
  }

  @Test
  void damageToOtherEntityTypesIsAllowed() {
    assertTrue(integration.canDamage(player, mock(Monster.class)));
  }
}
