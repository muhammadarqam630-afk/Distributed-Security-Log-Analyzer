# Application security guide

In a checkout containing [Phase 19](https://github.com/muhammadarqam630-afk/Distributed-Security-Log-Analyzer/pull/50), open **Security settings**. Select the coordinator identity and trust stores, plus their password files. Validate them and enable **Require authenticated TLS for external workers**.

Configure each remote worker with its own identity and trust configuration. Match the worker certificate IP and worker ID to the TSV. Share certificates and password files through your deployment process. Keep private material outside the repository and restrict its filesystem permissions.

Use **Audit log** to filter structured recent events. **Mask identities** hides live table identities and excludes them from search. Raw reports and CSV files retain their original contents. The [backend TLS guide](../phase-19-backend-security.md) describes certificate roles and provisioning requirements.
