# Phase 6 — DSLA Distributed Communication Protocol

**Protocol version:** 1  
**Contributor:** Muhammad Arqam  
**Project:** Distributed Security Log Analyzer

## 1. Purpose

The DSLA distributed communication protocol defines how a coordinator sends authentication-log analysis tasks to independent Java worker processes and receives partial analysis results.

TCP sockets provide ordered and reliable byte-stream communication. Application-level framing identifies individual messages.

The implementation does not use native Java object serialization or deserialization.

## 2. Frame structure

All multibyte numeric values use big-endian encoding.

| Field | Size | Value |
|---|---:|---|
| Magic | 4 bytes | 0x44534C41 |
| Version | 2 bytes | 1 |
| Message type | 1 byte | Task = 1, Response = 2 |
| Payload length | 4 bytes | Positive signed integer |
| Payload | Variable | Explicitly encoded fields |

The fixed header occupies 11 bytes.

Maximum payload length is 16,777,216 bytes.

## 3. Primitive data representation

- Integer: signed 32-bit value.
- Long: signed 64-bit value.
- Boolean: one byte, exactly 0 or 1.
- UUID: two consecutive 64-bit values, most-significant bits first.
- String: signed 32-bit UTF-8 byte length followed by the exact encoded bytes.
- Null string: length -1 with no subsequent bytes.
- Empty string: length 0.
- Maximum encoded string length: 256 bytes.

Malformed UTF-8 sequences and unsupported boolean values are rejected.

## 4. Processing modes

| Mode | Wire code |
|---|---:|
| SEQUENTIAL | 1 |
| MULTITHREADED | 2 |
| FORK_JOIN | 3 |

Wire codes are explicitly defined and do not depend on Java enum ordinal positions.

## 5. Distributed task payload

Fields appear in this exact order:

| Field | Encoding |
|---|---|
| Task identifier | UUID |
| Start index | Integer |
| Processing mode | One-byte wire code |
| Parallelism | Integer |
| Task threshold | Integer |
| Failure threshold | Integer |
| Record count | Integer |
| Network log records | Repeated record representation |

Start indices are zero-based.

The exclusive end index equals the start index plus record count.

A task contains between 1 and 4096 records.

Parallelism is between 1 and 32. Task and failure thresholds must be positive.

## 6. Network log record representation

Each record begins with a strict boolean presence flag.

For a present record, the following nullable strings appear in order:

1. Timestamp.
2. IP address.
3. Username.
4. Authentication status.

An absent record contains only the presence flag.

Invalid authentication-log content is preserved for analysis. Invalid protocol structure is rejected.

Oversized fields are rejected rather than truncated.

## 7. Task response payload

| Field | Encoding |
|---|---|
| Task identifier | UUID |
| Start index | Integer |
| Record count | Integer |
| Worker identifier | UTF-8 string |
| Processing mode | One-byte wire code |
| Success flag | Strict boolean |
| Processing duration | Long, nanoseconds |

When success is true, these fields are followed by partial statistics.

When success is false, these fields are followed by a nonblank error-message string.

A failed response must not contain partial statistics.

Worker-reported processing duration excludes unspecified network transfer time. It must not be interpreted as complete coordinator execution time.

## 8. Partial statistics representation

| Field | Encoding |
|---|---|
| Total records | Integer |
| Successful logins | Integer |
| Failed logins | Integer |
| Invalid records | Integer |
| Failures by IP | Failure map |
| Failures by username | Failure map |

Each failure map contains:

- Entry count as an integer.
- Repeated UTF-8 key and positive integer value.

Map entries are encoded in lexicographic key order.

Duplicate keys are rejected.

Each map's values must sum to the number of failed logins.

The total number of records must equal successful, failed and invalid records combined.

## 9. Protocol validation

The codec rejects:

- Incorrect magic values.
- Unsupported versions.
- Unexpected message types.
- Negative, zero or oversized frame lengths.
- Truncated messages.
- Invalid collection sizes.
- Unsupported processing modes.
- Invalid task ranges.
- Integer overflow.
- Invalid boolean encodings.
- Malformed UTF-8.
- Oversized strings.
- Duplicate failure-map keys.
- Inconsistent result counts.
- Unexpected trailing payload bytes.

The maximum failure-map entry count in one response is 4096.

## 10. Retry semantics

A retry must reuse the original task identifier and record range.

Remote execution may occur more than once when a network connection fails after worker processing.

The coordinator must accept and aggregate each task result at most once.

Retries and task reassignment belong to the coordinator scheduler and are not implemented by the message codec.

## 11. Security limitations

Protocol version 1 provides structural validation and bounded encoding.

It does not provide TLS encryption, message authentication or cryptographically authenticated worker identities.

Use synthetic datasets on localhost or a trusted, authorized laboratory LAN. Do not expose workers to the public internet.

Timeouts, connection-handler limits and resource cleanup must be enforced by the socket implementation.

## 12. Implementation

- `com.dsla.distributed.protocol.ProtocolConstants`
- `com.dsla.distributed.protocol.ProtocolException`
- `com.dsla.distributed.protocol.MessageCodec`
- `com.dsla.distributed.model.ProcessingMode`
- `com.dsla.distributed.model.NetworkLogRecord`
- `com.dsla.distributed.model.DistributedTask`
- `com.dsla.distributed.model.PartialStatistics`
- `com.dsla.distributed.model.TaskResponse`

## 13. Validation evidence

Actual automated test results:

[Phase 6 Protocol Test Results](phase-6-arqam-protocol-test-results.md)

### Targeted protocol tests

![Targeted Phase 6 protocol tests](screenshots/phase-06/arqam/02-protocol-tests.png)

### Malformed-message rejection tests

![Malformed protocol message rejection](screenshots/phase-06/arqam/03-malformed-message-tests.png)

### Combined regression tests

![Complete regression suite](screenshots/phase-06/arqam/04-protocol-regression-tests.png)

Socket and LAN validation are separate development stages.