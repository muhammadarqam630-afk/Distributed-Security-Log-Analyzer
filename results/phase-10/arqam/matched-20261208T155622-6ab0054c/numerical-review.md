# Reproducing the Windows benchmark input hashes

The recorded dataset hashes use CRLF line endings. On an LF checkout, restore CRLF in memory before hashing the three input CSVs. This reproduced the recorded SHA-256 for 1,000, 10,000 and 100,000 records. Across seven engines and these three sizes, the 21 published median times also agreed with the medians recomputed from 105 archived timings. This verification used archived measurements.
