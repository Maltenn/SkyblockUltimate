# A shared memory reads once, not once per feature

The panel budget of terminals sat at its limit (`BudgetTest`, `terminal ..., panel`), so a build failed by chance. Every feature that
opened `StorageStore` had added a panel provider that did the same reading. Now the first of them reads for all, and the next one
goes on when it is turned off. A new shared store that reads menus does the same. A panel provider first asks whether the menu holds a
SkyBlock item at all (`contents.items().isEmpty()`): terminals do not. To see who costs what: `./gradlew :bench:run -PsbuPlain`.
