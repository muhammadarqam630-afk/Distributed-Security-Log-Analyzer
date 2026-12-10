package com.dsla.streaming;

import com.dsla.parser.AuthenticationLogDecoder.Attempt;

/** A decoded authentication event and its window disposition. */
public record MonitorEvent(Attempt attempt, boolean late) {}
