DSLA synthetic scaling datasets

The generator writes UTF-8 authentication CSVs with timestamp, ip, username and status fields.
Each 100-record group has 80 successes and 20 failures. Each smaller dataset is a prefix of the larger ones.

From the repository root, generate the 50-million-record test fixture with:
    py -3 datasets/DSLA-Datasets/generate_datasets.py 50000000

The generated CSVs stay local. The 50-million-record file needs about 2.47 GB of storage.
The generator replaces existing files with the same names in the output directory.
