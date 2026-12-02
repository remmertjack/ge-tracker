package com.getracker;

import lombok.AllArgsConstructor;
import lombok.Value;

/** What an offer looked like the last time we saw it. Stored per slot so progress made offline can be diffed. */
@Value
@AllArgsConstructor
class Snapshot
{
	/** When the offer was placed, unix ms; 0 if we did not see it happen. */
	long placed;
	boolean buy;
	int item;
	int total;
	long limit;
	int filled;
	long spent;
	boolean cancelled;
}
