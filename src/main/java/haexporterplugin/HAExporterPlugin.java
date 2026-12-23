package haexporterplugin;

import com.google.inject.Provides;
import javax.inject.Inject;

import haexporterplugin.data.ActivePrayers;
import haexporterplugin.data.HealthData;
import haexporterplugin.data.PrayerData;
import haexporterplugin.data.SpellbookData;
import haexporterplugin.notifiers.*;
import haexporterplugin.utils.EasterEggUtils;
import haexporterplugin.utils.HomeAssistUtils;
import haexporterplugin.utils.MessageBuilder;
import haexporterplugin.utils.PrayerUtils;
import haexporterplugin.utils.TickUtils;
import haexporterplugin.utils.Utils;
import haexporterplugin.utils.WorldUtils;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.*;
import net.runelite.api.events.*;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.*;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.loottracker.LootReceived;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.util.ImageUtil;

@Slf4j
@PluginDescriptor(
	name = "HA Exporter",
	description = "Export Game data to your HomeAssistant"
)
public class HAExporterPlugin extends Plugin
{
	// Sent to endpoints as X-Osrs-Exporter-Version. Must match `version` in build.gradle (checked by PluginVersionTest).
	public static final String PLUGIN_VERSION = "1.6.4";

	@Inject
	private Client client;

	@Inject
	private HAExporterConfig config;

	@Inject
	private MessageBuilder messageBuilder;

	@Inject
	private ClientToolbar clientToolbar;

    private NavigationButton navButton;
	private @Inject TickUtils tickUtils;
	private @Inject AchievementDiaryNotifier achievementDiaryNotifier;
	private @Inject CombatTaskNotifier combatTaskNotifier;
	private @Inject SuperiorNotifier superiorNotifier;
	private @Inject SlayerNotifier slayerNotifier;
	private @Inject StatusEffectsNotifier statusEffectsNotifier;
	private @Inject LevelNotifier levelNotifier;
	private @Inject ItemNotifier itemNotifier;
	private @Inject LootNotifier lootNotifier;
	private @Inject LocationNotifier locationNotifier;
	private @Inject DeathNotifier deathNotifier;
	private @Inject BankNotifier bankNotifier;
	private @Inject CollectionNotifier collectionNotifier;
	private @Inject EasterEggUtils easterEggUtils;
	private @Inject HomeAssistUtils homeAssistUtils;
	private boolean initialized = false;

	@Override
	protected void startUp() throws Exception
	{
        HAExporterPanel panel = injector.getInstance(HAExporterPanel.class);
		navButton = NavigationButton.builder()
			.tooltip("HA Exporter")
			.icon(ImageUtil.loadImageResource(getClass(), "/ha-exporter-icon.png"))
			.priority(420)
			.panel(panel)
			.build();
		clientToolbar.addNavigation(navButton);

		homeAssistUtils.startUp();
		panel.initialize();
		lootNotifier.init();

		log.debug("HA Exporter Started");
	}

	@Override
	protected void shutDown() throws Exception
	{
		messageBuilder.addEvent("clientShutdown", "Disabled");
		tickUtils.sendNow();
		// Stop resending queued payloads; the "Disabled" message above is still attempted once
		homeAssistUtils.shutDown();
		locationNotifier.reset();
		clientToolbar.removeNavigation(navButton);
	}

	@Subscribe
	public void onClientShutdown(ClientShutdown event)
	{
		if (!initialized) return;
		messageBuilder.addEvent("clientShutdown", "Shutdown");
		tickUtils.sendShutdown();
	}

	@Subscribe
	public void onAccountHashChanged(AccountHashChanged event)
	{
		// initialize() reads the hash itself, so only update once the player has been initialized
		if (!initialized) return;
		messageBuilder.setData("accounthash", Utils.accountHash(client.getAccountHash()));
	}

	@Subscribe
	public void onPlayerLootReceived(PlayerLootReceived playerLootReceived) {
		lootNotifier.onPlayerLootReceived(playerLootReceived);
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged gameStateChanged)
	{
		messageBuilder.setState(gameStateChanged.getGameState());
		levelNotifier.onGameStateChanged(gameStateChanged);
		collectionNotifier.onGameStateChanged(gameStateChanged);
		if (gameStateChanged.getGameState() == GameState.HOPPING)
		{
			initialized = false;
			locationNotifier.reset();
			bankNotifier.reset();
			slayerNotifier.reset();
			statusEffectsNotifier.reset();
		}
		if (gameStateChanged.getGameState() == GameState.LOGIN_SCREEN)
		{
			messageBuilder.addEvent("clientShutdown", "Logout");
			tickUtils.sendNow();
			initialized = false;
			messageBuilder.resetData();
			locationNotifier.reset();
			bankNotifier.reset();
			slayerNotifier.reset();
			statusEffectsNotifier.reset();
		}
	}

	@Subscribe
	public void onStatChanged(StatChanged statChanged)
	{
		var exp = statChanged.getSkill();

		if (statChanged.getSkill() == Skill.HITPOINTS){
			HealthData health = new HealthData(statChanged.getBoostedLevel(), client.getRealSkillLevel(Skill.HITPOINTS));
			// Also fires for gained xp, which doesn't change the points
			boolean changed = !health.equals(messageBuilder.getPlayer().getHealth());
			messageBuilder.setData("health", health);
			if (changed && config.sendHealthInstantly()) {
				tickUtils.sendChange();
			}
		}
		if (statChanged.getSkill() == Skill.PRAYER){
			PrayerData prayer = new PrayerData(statChanged.getBoostedLevel(), client.getRealSkillLevel(Skill.PRAYER));
			// Also fires for gained xp, which doesn't change the points
			boolean changed = !prayer.equals(messageBuilder.getPlayer().getPrayerPoints());
			messageBuilder.setData("prayer", prayer);
			if (changed && config.sendPrayerInstantly()) {
				tickUtils.sendChange();
			}
		}
	}

	@Subscribe(priority = 1) // run before the base loot tracker plugin
	public void onChatMessage(ChatMessage chatMessage) {
		String source = chatMessage.getName() != null && !chatMessage.getName().isEmpty() ? chatMessage.getName() : chatMessage.getSender();
		switch (chatMessage.getType()){
			case GAMEMESSAGE:
				if ("runelite".equals(source)) {
					// filter out plugin-sourced chat messages
					return;
				}
				lootNotifier.onGameMessage(chatMessage.getMessage());
				deathNotifier.onGameMessage(chatMessage.getMessage());
				combatTaskNotifier.onChatMessage(chatMessage);
				achievementDiaryNotifier.onChatMessage(chatMessage);
				superiorNotifier.onChatMessage(chatMessage);
				collectionNotifier.onChatMessage(chatMessage);
				break;
		}

	}

	@Subscribe(priority = 1) // run before the base loot tracker plugin
	public void onServerNpcLoot(ServerNpcLoot serverNpcLoot) {
		// temporarily only use new event when needed
		int npcId = serverNpcLoot.getComposition().getId();
		var name = serverNpcLoot.getComposition().getName();
		if (npcId != NpcID.YAMA && npcId != NpcID.HESPORI && !name.startsWith("Hallowed Sepulchre")) {
			return;
		}

		lootNotifier.onServerNpcLoot(serverNpcLoot);
	}

	@Subscribe(priority = 1) // run before the base loot tracker plugin
	public void onNpcLootReceived(NpcLootReceived npcLootReceived) {
		if (npcLootReceived.getNpc().getId() == NpcID.YAMA) {
			// handled by ServerNpcLoot, but return just in case
			return;
		}

		lootNotifier.onNpcLootReceived(npcLootReceived);
	}

	@Subscribe
	public void onLootReceived(LootReceived lootReceived) {
		lootNotifier.onLootReceived(lootReceived);
	}

	@Subscribe
	public void onScriptPreFired(ScriptPreFired event) {
		deathNotifier.onScript(event);
		collectionNotifier.onScript(event);
	}

	@Subscribe
	public void onActorDeath(ActorDeath actor) {
		deathNotifier.onActorDeath(actor);
		if (client.getLocalPlayer() == actor.getActor()){
			easterEggUtils.playGarbage();
		}
	}

	@Subscribe
	public void onInteractingChanged(InteractingChanged event) {
		deathNotifier.onInteraction(event);
	}

	@Subscribe
	public void onWidgetLoaded(WidgetLoaded event) {
		bankNotifier.onWidgetLoaded(event.getGroupId());
	}

	@Subscribe
	public void onWidgetClosed(WidgetClosed event) {
		bankNotifier.onWidgetClosed(event.getGroupId());
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event) {
		bankNotifier.onItemContainerChanged(event.getContainerId());
	}

	@Subscribe
	public void onNpcSpawned(NpcSpawned npcSpawned) {
		superiorNotifier.onNpcSpawned(npcSpawned);
	}

	@Subscribe
	public void onGameTick(GameTick gameTick){
		tickUtils.onTick();

		updateSpellbook();
		updateActivePrayers();

		levelNotifier.onTick();
		itemNotifier.onTick();
		locationNotifier.onTick();
		bankNotifier.onTick();
		superiorNotifier.onGameTick();
		slayerNotifier.onTick();
		statusEffectsNotifier.onTick();

		if (!initialized){
			initialize();
		}

		tickUtils.sendOnSendRate();
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event) {
		messageBuilder.setTickDelay(tickUtils.getSendRate());
		lootNotifier.onConfigChanged(event.getKey(), event.getNewValue());
	}

	@Provides
	HAExporterConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(HAExporterConfig.class);
	}

	private void initialize(){
		if (client.getLocalPlayer() != null){
			String name = client.getLocalPlayer().getName();

			messageBuilder.setData("world", String.valueOf(client.getWorld()));
			messageBuilder.setData("worldtypes", WorldUtils.getWorldTypeNames(client.getWorldType()));
			int accountType = client.getVarbitValue(VarbitID.IRONMAN);
			messageBuilder.setData("accounttype", String.valueOf(accountType));
            assert name != null;
            messageBuilder.setData("name", name);
			messageBuilder.setData("accounthash", Utils.accountHash(client.getAccountHash()));

			// Get and set Health & Prayer
			HealthData health = new HealthData(client.getBoostedSkillLevel(Skill.HITPOINTS), client.getRealSkillLevel(Skill.HITPOINTS));
			PrayerData prayer = new PrayerData(client.getBoostedSkillLevel(Skill.PRAYER), client.getRealSkillLevel(Skill.PRAYER));
			messageBuilder.setData("health", health);
			messageBuilder.setData("prayer", prayer);
			bankNotifier.restore();
			messageBuilder.setTickDelay(tickUtils.getSendRate());

			tickUtils.sendNow();

			initialized = true;
		}
	}

	private void updateSpellbook(){
		int spellbookId = client.getVarbitValue(VarbitID.SPELLBOOK);
		SpellbookData spellbook = new SpellbookData(spellbookId);
		messageBuilder.setData("spellbook", spellbook);
	}

	private void updateActivePrayers(){
		ActivePrayers activePrayers = new ActivePrayers(PrayerUtils.getActivePrayers(client));
		messageBuilder.setData("activePrayers", activePrayers);
	}

	@Subscribe
	public void onMenuOptionClicked(MenuOptionClicked event) {
		if (event.getMenuOption().equals("Eat") && (event.getItemId() == ItemID.KEBAB || event.getItemId() == ItemID.UGTHANKI_KEBAB || event.getItemId() == ItemID.SUPER_KEBAB || event.getItemId() == ItemID.VARLAMORIAN_KEBAB)) {
			easterEggUtils.playKebab();
		}
	}
}
