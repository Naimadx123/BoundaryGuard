package zone.vao.boundaryGuard.integrations;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldguard.LocalPlayer;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.bukkit.WorldGuardPlugin;
import com.sk89q.worldguard.protection.flags.Flags;
import com.sk89q.worldguard.protection.flags.StateFlag;
import org.bukkit.entity.Animals;
import org.bukkit.entity.AbstractHorse;
import org.bukkit.entity.Vehicle;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import zone.vao.boundaryGuard.Integration;
import zone.vao.boundaryGuard.enums.IntegrationType;
import com.sk89q.worldguard.protection.FailedLoadRegionSet;

public class WorldGuardIntg implements Integration {
  @Override
  public IntegrationType getType() { return IntegrationType.WORLDGUARD; }

  public WorldGuardIntg() {}
  public WorldGuardIntg(JavaPlugin owner, Plugin plugin) {}

  @Override
  public boolean canBuild(Player player, Location location) {
    return checkBuild(player, location, Flags.BLOCK_PLACE);
  }

  @Override
  public boolean canBreak(Player player, Location location) {
    return checkBuild(player, location, Flags.BLOCK_BREAK);
  }

  @Override
  public boolean canInteract(Player player, Location location) {
    return checkBuild(player, location, Flags.INTERACT);
  }

  @Override
  public boolean canInteract(Player player, Entity entity) {
    StateFlag flag = entity instanceof InventoryHolder ? Flags.CHEST_ACCESS
        : entity instanceof Vehicle || entity instanceof AbstractHorse ? Flags.RIDE : Flags.INTERACT;
    return checkBuild(player, entity.getLocation(), flag);
  }

  @Override
  public boolean canUse(Player player, Location location) {
    return checkBuild(player, location, Flags.USE);
  }

  @Override
  public boolean canDamage(Player player, Entity entity) {
    if (entity instanceof Animals) {
      return checkBuild(player, entity.getLocation(), Flags.DAMAGE_ANIMALS);
    }
    if (!(entity instanceof Player)) return true;

    LocalPlayer attacker = WorldGuardPlugin.inst().wrapPlayer(player);
    var query = WorldGuard.getInstance().getPlatform().getRegionContainer().createQuery();
    var target = BukkitAdapter.adapt(entity.getLocation());

    return query.testBuild(target, attacker, Flags.PVP)
        && query.queryState(attacker.getLocation(), attacker, Flags.PVP) != StateFlag.State.DENY;
  }

  private boolean checkBuild(Player player, Location location, StateFlag flag) {
    LocalPlayer localPlayer = WorldGuardPlugin.inst().wrapPlayer(player);
    return hasBypass(localPlayer, location)
        || WorldGuard.getInstance().getPlatform().getRegionContainer().createQuery()
            .testBuild(BukkitAdapter.adapt(location), localPlayer, flag);
  }

  @Override
  public boolean canUseItemInAir(Player player, Location location) {
    LocalPlayer localPlayer = WorldGuardPlugin.inst().wrapPlayer(player);
    var query = WorldGuard.getInstance()
        .getPlatform()
        .getRegionContainer()
        .createQuery();

    var regions = query.getApplicableRegions(BukkitAdapter.adapt(location));

    if (regions instanceof FailedLoadRegionSet) return false;

    return hasBypass(localPlayer, location)
        || regions.queryState(localPlayer, Flags.USE) != StateFlag.State.DENY;
  }

  private boolean hasBypass(LocalPlayer player, Location target) {
    return WorldGuard.getInstance().getPlatform().getSessionManager()
        .hasBypass(player, BukkitAdapter.adapt(target.getWorld()));
  }
}
