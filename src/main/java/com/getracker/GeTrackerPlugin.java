package com.getracker;

import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import javax.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.GrandExchangeOffer;
import net.runelite.api.GrandExchangeOfferState;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GrandExchangeOfferChanged;
import net.runelite.client.RuneLite;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.config.RuneScapeProfileType;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;

@Slf4j
@PluginDescriptor(
	name = "GE Tracker",
	description = "Appends every Grand Exchange fill to a small local CSV",
	tags = {"grand", "exchange", "ge", "flipping", "history", "csv"}
)
public class GeTrackerPlugin extends Plugin
{
	private static final String GROUP = "getracker";
	private static final File DIR = new File(RuneLite.RUNELITE_DIR, "ge-tracker");
	/** Offer updates this soon after login describe things that happened while offline. */
	private static final int LOGIN_BURST_TICKS = 2;

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private ConfigManager configManager;

	@Inject
	private ScheduledExecutorService executor;

	@Inject
	private Gson gson;

	private int loginTick = Integer.MIN_VALUE / 2;

	@Override
	protected void startUp()
	{
		clientThread.invokeLater(() ->
		{
			if (client.getGameState() != GameState.LOGGED_IN)
			{
				return;
			}
			GrandExchangeOffer[] offers = client.getGrandExchangeOffers();
			for (int slot = 0; slot < offers.length; slot++)
			{
				// An empty slot here says nothing new; only live offers are worth catching up on
				if (offers[slot] != null && offers[slot].getState() != GrandExchangeOfferState.EMPTY)
				{
					record(slot, offers[slot], true);
				}
			}
		});
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged e)
	{
		switch (e.getGameState())
		{
			case LOGGING_IN:
			case HOPPING:
			case CONNECTION_LOST:
				loginTick = client.getTickCount();
				break;
		}
	}

	@Subscribe
	public void onGrandExchangeOfferChanged(GrandExchangeOfferChanged e)
	{
		GrandExchangeOffer offer = e.getOffer();
		if (offer.getState() == GrandExchangeOfferState.EMPTY)
		{
			// The client also blanks every slot while logging in or hopping; that is not a collected offer
			if (client.getGameState() == GameState.LOGGED_IN && tracking())
			{
				configManager.unsetRSProfileConfiguration(GROUP, "slot" + e.getSlot());
			}
			return;
		}
		record(e.getSlot(), offer, client.getTickCount() <= loginTick + LOGIN_BURST_TICKS);
	}

	/** Main game only: leagues, deadman and beta worlds have separate economies. */
	private boolean tracking()
	{
		return configManager.getRSProfileKey() != null
			&& client.getEnvironment() == 0
			&& RuneScapeProfileType.getCurrent(client) == RuneScapeProfileType.STANDARD;
	}

	private void record(int slot, GrandExchangeOffer offer, boolean offline)
	{
		if (!tracking())
		{
			return;
		}

		GrandExchangeOfferState state = offer.getState();
		boolean buy = state == GrandExchangeOfferState.BUYING
			|| state == GrandExchangeOfferState.BOUGHT
			|| state == GrandExchangeOfferState.CANCELLED_BUY;
		boolean cancelled = state == GrandExchangeOfferState.CANCELLED_BUY
			|| state == GrandExchangeOfferState.CANCELLED_SELL;
		String key = "slot" + slot;
		Snapshot prev = load(key);
		long now = System.currentTimeMillis();
		Snapshot seen = new Snapshot(0, buy, offer.getItemId(), offer.getTotalQuantity(), offer.getPrice(),
			offer.getQuantitySold(), offer.getSpent(), cancelled);

		Snapshot cur = new Snapshot(OfferDiff.placedTime(now, prev, seen, offline), buy, seen.getItem(), seen.getTotal(),
			seen.getLimit(), seen.getFilled(), seen.getSpent(), cancelled);
		if (cur.equals(prev))
		{
			return;
		}

		String row = OfferDiff.row(now, slot, prev, cur, offline);
		configManager.setRSProfileConfiguration(GROUP, key, gson.toJson(cur));
		if (row != null)
		{
			String profile = configManager.getRSProfileKey();
			String name = profile.substring(profile.lastIndexOf('.') + 1).replaceAll("[^A-Za-z0-9_-]", "_");
			executor.execute(() -> append(name, row));
		}
	}

	private Snapshot load(String key)
	{
		String json = configManager.getRSProfileConfiguration(GROUP, key);
		try
		{
			return json == null ? null : gson.fromJson(json, Snapshot.class);
		}
		catch (JsonSyntaxException ex)
		{
			log.warn("discarding unreadable offer snapshot {}", key, ex);
			return null;
		}
	}

	private synchronized void append(String name, String row)
	{
		try
		{
			Files.createDirectories(DIR.toPath());
			Path file = DIR.toPath().resolve(name + ".csv");
			List<String> lines = new ArrayList<>();
			if (!Files.exists(file))
			{
				lines.add(OfferDiff.HEADER);
			}
			lines.add(row);
			Files.write(file, lines, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
		}
		catch (IOException ex)
		{
			log.warn("could not write GE row {}", row, ex);
		}
	}
}
