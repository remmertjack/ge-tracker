package com.getracker;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import com.google.gson.Gson;
import org.junit.Test;

public class OfferDiffTest
{
	private static Snapshot buy(int filled, long spent, boolean cancelled)
	{
		return new Snapshot(500, true, 453, 100, 225, filled, spent, cancelled);
	}

	private static String diff(Snapshot a, Snapshot b)
	{
		return OfferDiff.row(1000, 2, a, b, false);
	}

	@Test
	public void onlyFillsAreWritten()
	{
		assertNull(diff(null, buy(0, 0, false)));
		assertEquals("1000,500,2,B,453,40,8800,0,100,225,0", diff(buy(0, 0, false), buy(40, 8800, false)));
		assertEquals("1000,500,2,B,453,60,13500,0,100,225,0", diff(buy(40, 8800, false), buy(100, 22300, false)));
		assertNull(diff(buy(40, 8800, false), buy(40, 8800, false)));
	}

	@Test
	public void cancellingWritesNothingUnlessSomethingFilled()
	{
		assertNull(diff(buy(0, 0, false), buy(0, 0, true)));
		assertNull(diff(buy(40, 8800, false), buy(40, 8800, true)));
		assertEquals("1000,500,2,B,453,10,2200,0,100,225,0", diff(buy(40, 8800, false), buy(50, 11000, true)));
	}

	@Test
	public void relistingStartsOver()
	{
		assertEquals("1000,500,2,B,453,5,1125,0,100,225,0", diff(buy(100, 22300, false), buy(5, 1125, false)));
		// relisted elsewhere (e.g. mobile) while a cancelled offer was our last sight of the slot
		assertEquals("1000,500,2,B,453,60,13500,0,100,225,1",
			OfferDiff.row(1000, 2, buy(40, 8800, true), buy(60, 13500, false), true));
	}

	@Test
	public void cancelThatLosesToAFillIsTheSameOffer()
	{
		// seen live: emerald 383, cancelled at 0 filled, then complete half a second later
		assertEquals("1000,500,2,B,453,100,22300,0,100,225,0", diff(buy(0, 0, true), buy(100, 22300, false)));
		// partly filled: only the new units count
		assertEquals("1000,500,2,B,453,60,13500,0,100,225,0", diff(buy(40, 8800, true), buy(100, 22300, false)));
		assertNull(diff(buy(40, 8800, true), buy(40, 8800, false)));
		assertEquals(500, OfferDiff.placedTime(1000, buy(40, 8800, true), buy(100, 22300, false), false));
	}

	@Test
	public void modifyingPriceKeepsEarlierFills()
	{
		assertEquals("1000,500,2,B,453,5,1150,0,100,230,0",
			diff(buy(40, 8800, false), new Snapshot(500, true, 453, 100, 230, 45, 9950, false)));
	}

	@Test
	public void newPriceAfterCompletionIsNewOffer()
	{
		assertEquals("1000,500,2,B,453,100,23000,0,100,230,0",
			diff(buy(100, 22300, false), new Snapshot(500, true, 453, 100, 230, 100, 23000, false)));
	}

	@Test
	public void placedTimeIsCarriedOrUnknown()
	{
		assertEquals(500, OfferDiff.placedTime(1000, buy(0, 0, false), buy(5, 1125, false), false));
		assertEquals(1000, OfferDiff.placedTime(1000, null, buy(0, 0, false), false));
		assertEquals(0, OfferDiff.placedTime(1000, null, buy(5, 1125, false), true));
	}

	@Test
	public void salesAreStoredAfterTax()
	{
		// seen live: emerald sold for 382, 375 coins received
		assertEquals("1000,500,0,S,1605,1,375,7,1,346,0", OfferDiff.row(1000, 0,
			new Snapshot(500, false, 1605, 1, 346, 0, 0, false), new Snapshot(500, false, 1605, 1, 346, 1, 382, false), false));
		assertEquals(0, GeTax.of(314, 1000, 3000));
		assertEquals(0, GeTax.of(13190, 1, 14_000_000));
		assertEquals(5_000_000, GeTax.of(20997, 1, 1_500_000_000L));
	}

	@Test
	public void snapshotSurvivesJson()
	{
		Gson g = new Gson();
		assertEquals(buy(40, 8800, false), g.fromJson(g.toJson(buy(40, 8800, false)), Snapshot.class));
	}
}
