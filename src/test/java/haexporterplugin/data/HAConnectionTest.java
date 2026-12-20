package haexporterplugin.data;

import com.google.gson.Gson;
import org.junit.Test;

import static org.junit.Assert.*;

public class HAConnectionTest
{
	@Test
	public void testTogglesAreOnUntilTurnedOff()
	{
		HAConnection conn = new HAConnection("https://ha.local:8123", "tok");
		assertTrue(conn.isIncludeInventory());
		assertTrue(conn.isIncludeEquipment());
		assertTrue(conn.isIncludeActivePrayers());
		assertTrue(conn.isIncludeBankValue());
		assertTrue(conn.isIncludeLocation());

		conn.setIncludeInventory(false);
		conn.setIncludeEquipment(false);
		conn.setIncludeActivePrayers(false);
		conn.setIncludeBankValue(false);
		conn.setIncludeLocation(false);
		assertFalse(conn.isIncludeInventory());
		assertFalse(conn.isIncludeEquipment());
		assertFalse(conn.isIncludeActivePrayers());
		assertFalse(conn.isIncludeBankValue());
		assertFalse(conn.isIncludeLocation());
	}

	// Connections stored by older versions have no toggle fields, which must then read as on
	@Test
	public void testStoredConnectionWithoutTogglesHasEverythingOn()
	{
		HAConnection conn = new Gson().fromJson("{\"baseUrl\":\"https://ha.local:8123\",\"token\":\"tok\"}", HAConnection.class);

		assertEquals("https://ha.local:8123", conn.getBaseUrl());
		assertEquals("tok", conn.getToken());
		assertTrue(conn.isEnabled());
		assertTrue(conn.isIncludeInventory());
		assertTrue(conn.isIncludeEquipment());
		assertTrue(conn.isIncludeActivePrayers());
		assertTrue(conn.isIncludeBankValue());
		assertTrue(conn.isIncludeSlayerTask());
		assertTrue(conn.isIncludeStatusEffects());
		assertTrue(conn.isIncludeLocation());
		assertTrue(conn.isIncludeLootEvents());
		assertTrue(conn.isIncludeDeathEvents());
		assertTrue(conn.isIncludeLevelUpEvents());
		assertTrue(conn.isIncludeAchievementDiaryEvents());
		assertTrue(conn.isIncludeCombatTaskEvents());
		assertTrue(conn.isIncludeSuperiorEvents());
		assertTrue(conn.isIncludeSlayerEvents());
		assertTrue(conn.isIncludeCollectionLogEvents());
	}

	@Test
	public void testDisplayNameFallsBackToTheUrl()
	{
		HAConnection conn = new HAConnection("https://ha.local:8123", "tok");
		assertEquals("https://ha.local:8123", conn.getDisplayName());

		conn.setFriendlyName("   ");
		assertEquals("https://ha.local:8123", conn.getDisplayName());

		conn.setFriendlyName("Living Room HA");
		assertEquals("Living Room HA", conn.getDisplayName());
	}
}
