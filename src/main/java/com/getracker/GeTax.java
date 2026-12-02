package com.getracker;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** GE sales tax: 2% of each unit's price, rounded down, at most 5m per unit. */
final class GeTax
{
	// Old school bond and basic tools; may be incomplete
	private static final Set<Integer> EXEMPT = new HashSet<>(Arrays.asList(
		13190, 1755, 5325, 1785, 2347, 1733, 233, 5341, 8794, 5329, 5343, 1735, 952, 5331));

	private GeTax()
	{
	}

	/** Uses the average unit price, so a fill made at several prices can be off by a few gp. */
	static long of(int item, int qty, long gross)
	{
		if (qty <= 0 || EXEMPT.contains(item))
		{
			return 0;
		}
		return qty * Math.min(gross / qty * 2 / 100, 5_000_000L);
	}
}
