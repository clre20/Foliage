# optional-types

A listener that mentions classes of a plugin that is not installed (`opt.*`: compile with them, leave them out of the jar). Paper registers its events, because no signature names those classes. Up to r43 the bridges did, `getDeclaredMethods` failed and all handlers of the listener were lost ("Failed to register events for class ... does not exist").

Expected in the log: `OPT event OK` and `OPT calls OK`.
