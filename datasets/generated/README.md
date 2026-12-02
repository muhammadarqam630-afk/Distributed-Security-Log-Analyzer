# Generated Performance Datasets

This directory stores synthetic authentication datasets
used for Phase 3 performance benchmarking.

Generated CSV files are excluded from Git because they
can be reproduced using DatasetGenerator.java.

## Configuration

- Default random seed: 42
- Successful records: 80 percent per complete 100-record group
- Failed records: 20 percent per complete 100-record group
- Input format: timestamp,ip,username,status

## Dataset Sizes

| File | Records |
|---|---:|
| auth_1000.csv | 1,000 |
| auth_10000.csv | 10,000 |
| auth_100000.csv | 100,000 |
| auth_1000000.csv | 1,000,000 |

All generated authentication records are synthetic.

The CSV header is not included in the record count.