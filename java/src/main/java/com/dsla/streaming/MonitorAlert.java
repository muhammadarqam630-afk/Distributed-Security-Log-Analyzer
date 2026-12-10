package com.dsla.streaming;

import com.dsla.model.SecurityAlert;

import java.time.LocalDateTime;

/** A delivery sequence and source event time for ordering alerts in a UI. */
public record MonitorAlert(long sequence, LocalDateTime eventTime, SecurityAlert alert) {
}
