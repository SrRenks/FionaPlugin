import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;

/**
 * Parses {@code /decay} and its admin tools. The gameplay operations stay in
 * {@link DecayModule}; this class owns argument handling and the messages.
 */
final class DecayCommands implements CommandExecutor {
    private final DecayModule decay;

    DecayCommands(DecayModule decay) {
        this.decay = decay;
    }

    private static org.bukkit.World world(CommandSender sender) {
        return sender instanceof org.bukkit.entity.Player p ? p.getWorld()
                : sender.getServer().getWorlds().get(0);
    }

    private static boolean isAdmin(String sub) {
        return sub.equalsIgnoreCase("import") || sub.equalsIgnoreCase("simulate")
                || sub.equalsIgnoreCase("damage") || sub.equalsIgnoreCase("classify")
                || sub.equalsIgnoreCase("policy") || sub.equalsIgnoreCase("resync");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sender.sendMessage("decay: " + decay.stats());
            return true;
        }
        if (args.length == 4 && args[0].equalsIgnoreCase("damage")) {
            try {
                sender.sendMessage("damage " + args[1] + "," + args[2] + "," + args[3] + " = "
                        + decay.damageAt(world(sender),
                        Integer.parseInt(args[1]), Integer.parseInt(args[2]), Integer.parseInt(args[3])));
            } catch (NumberFormatException ex) {
                sender.sendMessage("usage: /decay damage <x> <y> <z>");
            }
            return true;
        }
        if (args.length == 4 && args[0].equalsIgnoreCase("policy")) {
            try {
                int x = Integer.parseInt(args[1]), y = Integer.parseInt(args[2]), z = Integer.parseInt(args[3]);
                org.bukkit.block.Block b = world(sender).getBlockAt(x, y, z);
                sender.sendMessage("policy " + x + "," + y + "," + z + " = " + decay.policyKind(b)
                        + " material=" + b.getType());
            } catch (NumberFormatException ex) {
                sender.sendMessage("usage: /decay policy <x> <y> <z>");
            }
            return true;
        }
        if (args.length > 0 && isAdmin(args[0]) && !sender.hasPermission("fiona.decay.admin")) {
            sender.sendMessage("sem permissao: fiona.decay.admin");
            return true;
        }
        if (args.length == 7 && args[0].equalsIgnoreCase("import")) {
            try {
                sender.sendMessage(decay.importArea(world(sender),
                        Integer.parseInt(args[1]), Integer.parseInt(args[2]), Integer.parseInt(args[3]),
                        Integer.parseInt(args[4]), Integer.parseInt(args[5]), Integer.parseInt(args[6])));
            } catch (NumberFormatException ex) {
                sender.sendMessage("usage: /decay import <x1> <y1> <z1> <x2> <y2> <z2>");
            }
            return true;
        }
        if (args.length <= 2 && args[0].equalsIgnoreCase("resync")) {
            int radius = 32;
            if (args.length == 2) {
                try { radius = Math.max(1, Math.min(256, Integer.parseInt(args[1]))); }
                catch (NumberFormatException ex) { sender.sendMessage("usage: /decay resync [radius]"); return true; }
            }
            org.bukkit.Location loc = sender instanceof org.bukkit.entity.Player p ? p.getLocation()
                    : sender.getServer().getWorlds().get(0).getSpawnLocation();
            sender.sendMessage(decay.resync(loc.getWorld(), loc.getBlockX(), loc.getBlockZ(), radius));
            return true;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("simulate")) {
            try {
                sender.sendMessage(decay.simulate(Integer.parseInt(args[1]), 20));
            } catch (NumberFormatException ex) {
                sender.sendMessage("usage: /decay simulate <days>");
            }
            return true;
        }
        if (args.length == 4 && args[0].equalsIgnoreCase("classify")) {
            try {
                sender.sendMessage(decay.classifyAt(world(sender), Integer.parseInt(args[1]),
                        Integer.parseInt(args[2]), Integer.parseInt(args[3])));
            } catch (NumberFormatException ex) {
                sender.sendMessage("usage: /decay classify <x> <y> <z>");
            }
            return true;
        }
        sender.sendMessage("decay: " + decay.stats());
        return true;
    }
}
