package haexporterplugin.utils;

import com.google.gson.JsonObject;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;
import static org.mockito.Mockito.when;

public class HomeAssistUtilsFilterTest extends HomeAssistUtilsTestBase
{
	private static final String PAYLOAD = "{"
		+ "\"player\":{"
		+ "\"name\":\"PlayerName\","
		+ "\"location\":{\"x\":1640,\"y\":9562,\"plane\":0,\"isOnBoat\":false},"
		+ "\"locationTrail\":[{\"x\":1640,\"y\":9562,\"plane\":0,\"isOnBoat\":false,\"timestamp\":1735689600000}],"
		+ "\"bank\":{\"value\":1500000000,\"readAt\":1735689600000}"
		+ "},"
		+ "\"events\":["
		+ "{\"type\":\"levelUp\",\"data\":[{\"skill\":\"Attack\",\"level\":99}]}"
		+ "]}";

	// Either switch being off is enough
	@Test
	public void testLocationSwitchesRemoveLocationAndTrail()
	{
		connection.setIncludeLocation(false);
		assertNoLocation(filter());

		connection.setIncludeLocation(true);
		when(config.includeLocation()).thenReturn(false);
		assertNoLocation(filter());
	}

	// Death and superior events hold coordinates; a slayer task's location is the name of an area
	@Test
	public void testLocationSwitchRemovesCoordinatesFromEvents()
	{
		String payload = "{\"player\":{},\"events\":["
			+ "{\"type\":\"death\",\"data\":{\"valueLost\":5,\"location\":{\"x\":3100,\"y\":3700,\"plane\":0}}},"
			+ "{\"type\":\"slayerTaskAssigned\",\"data\":{\"location\":\"Catacombs of Kourend\"}},"
			+ "{\"type\":\"clientShutdown\",\"data\":\"Logout\"}]}";
		assertEquals(payload, homeAssistUtils.applyConnectionFilters(payload, connection));

		connection.setIncludeLocation(false);
		assertEquals(payload.replace(",\"location\":{\"x\":3100,\"y\":3700,\"plane\":0}", ""),
			homeAssistUtils.applyConnectionFilters(payload, connection));
	}

	@Test
	public void testTrailKeptWhenOtherDataIsFiltered()
	{
		connection.setIncludeInventory(false);
		connection.setIncludeLevelUpEvents(false);

		JsonObject filtered = filter();

		assertEquals(1, filtered.getAsJsonObject("player").getAsJsonArray("locationTrail").size());
		assertTrue(filtered.getAsJsonObject("player").has("bank"));
		assertEquals(List.of(), eventTypes(filtered));
	}

	// Either switch being off drops the bank value and nothing else
	@Test
	public void testBankValueSwitches()
	{
		connection.setIncludeBankValue(false);
		assertNoBank(filter());

		connection.setIncludeBankValue(true);
		JsonObject kept = filter();
		assertEquals(1_500_000_000L, kept.getAsJsonObject("player").getAsJsonObject("bank").get("value").getAsLong());

		when(config.includeBankValue()).thenReturn(false);
		assertNoBank(filter());
	}

	// The wilderness level follows the location switches too; the rest of the status only its own
	@Test
	public void testStatusSwitches()
	{
		String payload = "{\"player\":{\"location\":{\"x\":3100,\"y\":3700,\"plane\":0},"
			+ "\"status\":{\"runEnergy\":50,\"wilderness\":{\"level\":23},\"effects\":[]}}}";

		connection.setIncludeLocation(false);
		JsonObject status = gson.fromJson(homeAssistUtils.applyConnectionFilters(payload, connection), JsonObject.class)
			.getAsJsonObject("player").getAsJsonObject("status");
		assertEquals(50, status.get("runEnergy").getAsInt());
		assertFalse(status.has("wilderness"));

		connection.setIncludeLocation(true);
		connection.setIncludeStatusEffects(false);
		assertFalse(gson.fromJson(homeAssistUtils.applyConnectionFilters(payload, connection), JsonObject.class)
			.getAsJsonObject("player").has("status"));
	}

	private JsonObject filter()
	{
		return gson.fromJson(homeAssistUtils.applyConnectionFilters(PAYLOAD, connection), JsonObject.class);
	}

	private static void assertNoLocation(JsonObject filtered)
	{
		assertFalse(filtered.getAsJsonObject("player").has("location"));
		assertFalse(filtered.getAsJsonObject("player").has("locationTrail"));
		assertEquals(List.of("levelUp"), eventTypes(filtered));
	}

	private static void assertNoBank(JsonObject filtered)
	{
		JsonObject player = filtered.getAsJsonObject("player");
		assertFalse(player.has("bank"));
		assertTrue(player.has("location"));
		assertEquals(List.of("levelUp"), eventTypes(filtered));
	}

	private static List<String> eventTypes(JsonObject payload)
	{
		List<String> types = new ArrayList<>();
		payload.getAsJsonArray("events").forEach(event -> types.add(event.getAsJsonObject().get("type").getAsString()));
		return types;
	}
}
