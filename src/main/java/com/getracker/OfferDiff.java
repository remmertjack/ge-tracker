package com.getracker;

/** Pure logic: turns (previous snapshot, current snapshot) into at most one CSV row, one per fill. */
final class OfferDiff
{
	/** qty/gp are what this fill added; on sales gp is after tax, so gp + tax is the sale price. placed is 0 if unknown. offline=1: it filled while logged out, so t is the login time. */
	static final String HEADER = "t,placed,slot,side,item,qty,gp,tax,total,limit,offline";

	private OfferDiff()
	{
	}

	/**
	 * A price change alone is a "Modify offer", unless the old offer had already finished.
	 * A cancel that loses the race with a fill shows up as cancelled, then active or complete again. While online
	 * that is still the same offer, because a real relist empties the slot first and that clears the snapshot.
	 */
	static boolean sameOffer(Snapshot prev, Snapshot cur, boolean offline)
	{
		return prev != null
			&& prev.isBuy() == cur.isBuy()
			&& prev.getItem() == cur.getItem()
			&& prev.getTotal() == cur.getTotal()
			&& prev.getFilled() <= cur.getFilled()
			&& prev.getSpent() <= cur.getSpent()
			&& (!offline || !prev.isCancelled() || cur.isCancelled())
			&& (prev.getLimit() == cur.getLimit() || !(prev.isCancelled() || prev.getFilled() == prev.getTotal()));
	}

	static long placedTime(long now, Snapshot prev, Snapshot cur, boolean offline)
	{
		return sameOffer(prev, cur, offline) ? prev.getPlaced() : offline ? 0 : now;
	}

	/** The row for this change, or null if nothing new filled. */
	static String row(long t, int slot, Snapshot prev, Snapshot cur, boolean offline)
	{
		boolean same = sameOffer(prev, cur, offline);
		int qty = cur.getFilled() - (same ? prev.getFilled() : 0);
		if (qty <= 0)
		{
			return null;
		}
		long gp = cur.getSpent() - (same ? prev.getSpent() : 0);
		long tax = cur.isBuy() ? 0 : GeTax.of(cur.getItem(), qty, gp);
		return t + "," + cur.getPlaced() + "," + slot + "," + (cur.isBuy() ? 'B' : 'S') + "," + cur.getItem() + "," + qty
			+ "," + (gp - tax) + "," + tax + "," + cur.getTotal() + "," + cur.getLimit() + "," + (offline ? 1 : 0);
	}
}
