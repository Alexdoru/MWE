package fr.alexdoru.mwe.api;

import fr.alexdoru.configlib.api.IRenderer;
import fr.alexdoru.mwe.MWE;
import fr.alexdoru.mwe.api.asm.IClassNodeTransformer;
import fr.alexdoru.mwe.api.enums.MWSkin;
import fr.alexdoru.mwe.api.enums.MWTeam;
import fr.alexdoru.mwe.api.utils.StringUtil;
import fr.alexdoru.mwe.asm.MWELoadingPlugin;
import fr.alexdoru.mwe.asm.interfaces.ChatComponentTextAccessor;
import fr.alexdoru.mwe.chat.ChatUtil;
import fr.alexdoru.mwe.chat.SkinChatHead;
import fr.alexdoru.mwe.data.AliasDataManager;
import fr.alexdoru.mwe.data.NameFormatter;
import fr.alexdoru.mwe.data.PlayerDataManager;
import fr.alexdoru.mwe.data.WdrDataManager;
import fr.alexdoru.mwe.features.FinalKillCounter;
import fr.alexdoru.mwe.features.PartyDetection;
import fr.alexdoru.mwe.features.SquadHandler;
import fr.alexdoru.mwe.http.requests.MojangNameToUUID;
import fr.alexdoru.mwe.http.requests.MojangUUIDToName;
import fr.alexdoru.mwe.scoreboard.ScoreboardTracker;
import fr.alexdoru.mwe.scoreboard.ScoreboardUtils;
import fr.alexdoru.mwe.utils.DelayedTask;
import fr.alexdoru.mwe.utils.MultithreadingUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.ResourceLocation;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;

import java.util.*;
import java.util.concurrent.Callable;
import java.util.concurrent.Future;

@SuppressWarnings({"unused", "UnusedReturnValue"})
public final class MWEApi {

    private MWEApi() {}

    public static final int API_VERSION = 1;

    /**
     * !!! To register your addon, copy to content of this method to your mod,
     * calling this method can cause your game to crash because this mod isn't
     * loaded yet when your mod will call this method. !!!
     * <p>
     * Register the main class of your addon, this should be the name of the class,
     * must be called before mods are constructed e.g. from a coremod.
     * The addon must implement {@link fr.alexdoru.mwe.api.IMWEAddon}.
     * For example : "net.myname.myaddon.MWEAddon"
     */
    @Deprecated
    public static void registerAddon(String classname) {
        final Object o = Launch.blackboard.computeIfAbsent("mwe.addons", k -> new ArrayList<>());
        if (o instanceof ArrayList) {
            //noinspection unchecked
            ((ArrayList<String>) o).add(classname);
        }
    }

    public static final class Alias {

        private Alias() {}

        /**
         * Returns true if the player has an alias
         */
        public static boolean hasAlias(@Nullable UUID id, @Nullable String playername) {
            return AliasDataManager.getAlias(id, playername) != null;
        }

        /**
         * Returns the alias for this player, if any
         */
        @Nullable
        public static String getAlias(@Nullable UUID id, @Nullable String playername) {
            return AliasDataManager.getAlias(id, playername);
        }

        /**
         * Sets the alias for the specified player
         */
        public static void setAlias(@Nullable UUID id, @Nullable String playername, String alias) {
            AliasDataManager.putAlias(id, playername, alias);
        }

        /**
         * Removes a player from the alias list, returns true if the player was succesfully removed
         */
        public static boolean removeAlias(@Nullable UUID id, @Nullable String playername) {
            return AliasDataManager.removeAlias(id, playername);
        }

    }

    public static final class Asm {

        private Asm() {}

        /**
         * !!! To register your ASM transformers, copy to content of this method to your mod,
         * calling this method can cause your game to crash because this mod isn't
         * loaded yet when your mod will call this method. !!!
         * <p>
         * Register your ASM transformers using the name of their class,
         * this must be called from the constructor of your coremod.
         * The transformer must implement {@link IClassNodeTransformer}.
         * For example : "net.myname.myaddon.asm.MinecraftTransformer"
         */
        @Deprecated
        public static void registerTransformer(String classname) {
            final Object o = Launch.blackboard.computeIfAbsent("mwe.transformers", k -> new ArrayList<>());
            if (o instanceof ArrayList) {
                //noinspection unchecked
                ((ArrayList<String>) o).add(classname);
            }
        }

        /**
         * Returns true if we are in an obfuscated environment
         */
        public static boolean isObfuscatedEnvironment() {
            return MWELoadingPlugin.isObf();
        }

    }

    public static final class Chat {

        private Chat() {}

        /**
         * Adds a message to the chat
         */
        public static void addChatMessage(String msg) {
            ChatUtil.addChatMessage(new ChatComponentText(msg));
        }

        /**
         * Adds a message to the chat
         */
        public static void addChatMessage(IChatComponent msg) {
            ChatUtil.addChatMessage(msg);
        }

        /**
         * Returns true if the IChatComponent already has a skin attached to
         */
        public static boolean hasChatHead(IChatComponent msg) {
            return msg instanceof ChatComponentTextAccessor && ((ChatComponentTextAccessor) msg).getSkinChatHead() != null;
        }

        /**
         * Adds a chat head to the IChatComponent
         *
         * @return true if it succeeds
         */
        public static boolean addChatHead(IChatComponent msg, ResourceLocation locationSkin) {
            return ChatUtil.addSkinToComponent(msg, locationSkin);
        }

        /**
         * Adds a chat head to the IChatComponent
         *
         * @return true if it succeeds
         */
        public static boolean addChatHead(IChatComponent msg, MWSkin skin) {
            if (msg instanceof ChatComponentTextAccessor && skin != null) {
                ((ChatComponentTextAccessor) msg).setSkinChatHead(skin.getSkinChatHead());
                return true;
            }
            return false;
        }

        /**
         * Adds a chat head to the IChatComponent
         *
         * @return true if it succeeds
         */
        public static boolean addChatHeadOfPlayer(IChatComponent msg, String playername) {
            return ChatUtil.addSkinToComponent(msg, playername);
        }

        /**
         * Gets the ResourceLocation of the skin attached to this IChatComponent
         */
        @Nullable
        public static ResourceLocation getSkin(IChatComponent msg) {
            if (msg instanceof ChatComponentTextAccessor) {
                final SkinChatHead skin = ((ChatComponentTextAccessor) msg).getSkinChatHead();
                if (skin != null) return skin.getSkin();
            }
            return null;
        }

    }

    public static final class Config {

        private Config() {}

        /**
         * Register your configuration class to the MWE config, your config settings
         * will appear in the MWE config menu. Fields and methods of the class
         * should be static and annotated with annotations from the fr.alexdoru.mwe.api.config package
         */
        public static void registerConfig(Class<?> clazz) {
            Objects.requireNonNull(clazz);
            MWE.INSTANCE().getConfigHandler().registerConfig(clazz);
        }

        /**
         * Saves the MWE config values to the config file
         */
        public static void saveConfig() {
            MWE.INSTANCE().getConfigHandler().saveConfig();
        }

        /**
         * Gets the MWE config gui screen
         */
        public static GuiScreen getConfigGuiScreen() {
            return MWE.INSTANCE().getConfigHandler().getConfigGuiScreen();
        }

        /**
         * Displays the MWE config gui screen
         */
        public static void displayConfigGuiScreen() {
            Tasks.queueSyncDelayedTask(() -> Minecraft.getMinecraft().displayGuiScreen(Config.getConfigGuiScreen()), 0);
        }

    }

    public static final class FinalKills {

        private FinalKills() {}

        /**
         * Returns the amount of final kills of a player
         */
        public static int getKillsOfPlayer(String playername) {
            final FinalKillCounter fkCounter = MWE.INSTANCE().getFinalKillCounter();
            if (fkCounter == null) return 0;
            return fkCounter.getKillsOfPlayer(playername);
        }

        /**
         * Returns the amount of final kills of a team
         */
        public static int getKillsOfTeam(MWTeam team) {
            final FinalKillCounter fkCounter = MWE.INSTANCE().getFinalKillCounter();
            if (fkCounter == null) return 0;
            return fkCounter.getKillsOfTeam(team);
        }

        /**
         * Returns the map of final kills of a team
         */
        @Nullable
        @Unmodifiable
        public static Map<String, Integer> getKillMapOfTeam(MWTeam team) {
            final FinalKillCounter fkCounter = MWE.INSTANCE().getFinalKillCounter();
            if (fkCounter == null) return null;
            return fkCounter.getKillMapOfTeam(team);
        }

        /**
         * Returns a sorted list of entries where the Keys are the Team, and the values are the amounts of finals for that team
         */
        @Nullable
        public static List<Map.Entry<MWTeam, Integer>> getSortedTeamKillsList() {
            final FinalKillCounter fkCounter = MWE.INSTANCE().getFinalKillCounter();
            if (fkCounter == null) return null;
            return fkCounter.getSortedTeamKillsList();
        }

    }

    public static final class Hud {

        private Hud() {}

        /**
         * Register a HUD to render
         */
        public static void registerHUD(@NotNull IRenderer renderer) {
            MWE.INSTANCE().getConfigHandler().getRendererManager().registerHUDRenderer(renderer);
        }

        /**
         * Adds an extra renderer to the squad HUD
         */
        public static void registerSquadHUDExtraRenderer(@NotNull ISquadInfoRenderer renderer) {
            MWE.INSTANCE().getMweRenderers().squadHUD.registerExtraRenderer(renderer);
        }

    }

    public static final class Hypixel {

        private Hypixel() {}

        /**
         * Returns the nick of the local player, if any
         */
        @Nullable
        public static String getLocalPlayerNick() {
            final String nick = MWEConfig.hypixelNick;
            return StringUtil.isNullOrEmpty(nick) ? null : nick;
        }
        
    }

    public static final class MojangApi {

        private MojangApi() {}

        /**
         * Queries the mojang api to get the name of a player from their UUID,
         * this should not be called from the main thread to avoid blocking
         */
        public static String getPlayerName(UUID id) throws Exception {
            return MojangUUIDToName.getName(id);
        }

        /**
         * Queries the mojang api to get the UUID of a player from their name,
         * this should not be called from the main thread to avoid blocking
         */
        public static IPlayerUUID getPlayerUUID(String playername) throws Exception {
            return MojangNameToUUID.getPlayerUUID(playername);
        }

    }

    public static final class MW {

        private MW() {}

        /**
         * Returns the number of arrows currently pinned to the specified player,
         * when playing Renegade during games of Mega Walls
         */
        public static int getRenegadeArrowsCountOfPlayer(String playername) {
            final List<Long> list = MWE.INSTANCE().getRenegadeTracker().getArrowsForPlayer(playername);
            return list != null ? list.size() : 0;
        }

    }

    public static final class Names {

        private Names() {}

        public static void registerTabNameModifier(@NotNull ITabNameModifier modifier) {
            Objects.requireNonNull(modifier);
            PlayerDataManager.registerTabNameModifier(modifier);
        }

        /**
         * Returns the player's name exactly as it is shown in the tablist
         */
        public static String getTablistName(@NotNull NetworkPlayerInfo netInfo) {
            return NameFormatter.getTablistName(netInfo);
        }

        /**
         * Returns the player's name formatted according to the vanilla team
         */
        public static String getVanillaName(@NotNull NetworkPlayerInfo netInfo) {
            return NameFormatter.getVanillaName(netInfo);
        }

        /**
         * Returns the name formatted accorded to teams with eventually the squadname
         */
        public static String getFormattedNameSimple(String playername) {
            return NameFormatter.getFormattedNameSimple(playername);
        }

        /**
         * Returns the name formatted accorded to teams with eventually the squadname
         */
        public static String getFormattedNameSimple(@NotNull NetworkPlayerInfo netInfo) {
            return NameFormatter.getFormattedNameSimple(netInfo);
        }

        /**
         * Returns the name of the player with additional prefix and suffix icons and the alias
         */
        public static String getFormattedName(@NotNull NetworkPlayerInfo netInfo, boolean showPrefix, boolean showSuffix, boolean showAlias) {
            return NameFormatter.getFormattedName(netInfo, showPrefix, showSuffix, showAlias);
        }

        /**
         * Refreshes the data of all players
         */
        public static void refreshAllPlayerData() {
            PlayerDataManager.refreshAllPlayerData();
        }

        /**
         * Refreshes the data of one player
         */
        public static void refreshPlayerData(String playername) {
            PlayerDataManager.refreshPlayerData(playername);
        }

        /**
         * Refreshes the data of one player
         */
        public static void refreshPlayerData(NetworkPlayerInfo netInfo) {
            PlayerDataManager.refreshPlayerData(netInfo);
        }

    }

    public static final class Partys {

        private Partys() {}

        /**
         * Returns the names of all players that have a party
         */
        @NotNull
        public static Set<String> getPlayersWithParty() {
            return PartyDetection.getPlayersWithParty();
        }

        /**
         * Returns a set containing the names of party members of a player, set might be empty
         */
        @NotNull
        public static Set<String> getPartyOf(String playername) {
            return PartyDetection.getPartyOf(playername);
        }

        /**
         * Returns the server ID of the current party data
         */
        @Nullable
        public static String getServerID() {
            return PartyDetection.getServerID();
        }

    }

    public static final class Player {

        private Player() {}

        /**
         * Returns an accessor to get and set certain player specific data
         */
        @NotNull
        public static IPlayerInfoAccessor getPlayerInfo(@NotNull EntityPlayer player) {
            return (IPlayerInfoAccessor) player;
        }

    }

    public static final class ReportList {

        private ReportList() {}

        /**
         * Returns true if the player is in the report list
         */
        public static boolean isPlayerReported(@NotNull UUID uuid, @Nullable String playername) {
            return WdrDataManager.getWdr(uuid, playername) != null;
        }

        /**
         * Returns information about the report for the player, might be null
         */
        @Nullable
        public static IReportInfo getReportInfoFor(@NotNull UUID uuid, @Nullable String playername) {
            return WdrDataManager.getWdr(uuid, playername);
        }

        /**
         * Adds a player to the reportlist
         */
        public static void addToReportList(@NotNull UUID uuid, @Nullable String playername, List<String> cheats) {
            WdrDataManager.addReport(uuid, playername, cheats);
        }

        /**
         * Removes a player from the reportlist, returns true if the player was succesfully removed
         */
        public static boolean removeFromReportList(@NotNull UUID uuid, @Nullable String playername) {
            return WdrDataManager.remove(uuid, playername);
        }

    }

    public static final class Scoreboard {

        private Scoreboard() {}

        /**
         * Use {@link Scoreboard#getScoreboardParser()}
         */
        @Deprecated
        public static IScoreboardParser getScoreboarParser() {
            return Scoreboard.getScoreboardParser();
        }

        /**
         * Returns the reference to the scoreboard parser singleton, this can be saved in a field
         */
        public static IScoreboardParser getScoreboardParser() {
            return ScoreboardTracker.getParser();
        }

        /**
         * Returns the contents of the scoreboard as a list of formatted Strings
         */
        public static List<String> getFormattedSidebarText() {
            return ScoreboardUtils.getFormattedSidebarText();
        }

        /**
         * Returns the contents of the scoreboard as a list of unformatted Strings
         */
        public static List<String> getUnformattedSidebarText() {
            return ScoreboardUtils.getUnformattedSidebarText();
        }

    }

    public static final class Squad {

        private Squad() {}

        /**
         * Returns true if the player is in the squad
         */
        public static boolean isSquadmate(String playername) {
            return SquadHandler.isSquadmate(playername);
        }

        /**
         * Adds a player to the squad
         */
        public static void addSquadmate(String playername) {
            SquadHandler.addPlayer(playername);
        }

        /**
         * Adds a player to the squad with a replacement name
         */
        public static void addSquadmate(String playername, String friendlyName) {
            SquadHandler.addPlayer(playername, friendlyName);
        }

        /**
         * Removes a player from the squad, returns true if the player was succesfully removed
         */
        public static boolean removeSquadmate(String playername) {
            return SquadHandler.removePlayer(playername);
        }

        /**
         * Returns an unmodifiable view of the squad map
         */
        public static Map<String, String> getSquadMap() {
            return SquadHandler.getSquad();
        }

    }

    public static final class Tasks {

        private Tasks() {}

        /**
         * Schedules a task to run asynchronously
         */
        public static Future<?> queueAsyncTask(Runnable c) {
            return MultithreadingUtil.addTaskToQueue(c);
        }

        /**
         * Schedules a task to run asynchronously
         */
        public static <V> Future<V> queueAsyncTask(Callable<V> c) {
            return MultithreadingUtil.addTaskToQueue(c);
        }

        /**
         * Schedules a task to run asynchronously on a single threaded executor
         */
        public static void queueIOTask(Runnable r) {
            MultithreadingUtil.queueIOTask(r);
        }

        /**
         * Schedules a task to run in X ticks on the main thread
         */
        public static void queueSyncDelayedTask(Runnable task, int ticks) {
            new DelayedTask(task, ticks);
        }

    }

}
