# Entity testing

- When GameTests are useful, aim for 1 to 3 focused scenarios per entity in total. Simple changes may need no new tests.
- Cover the entity's defining behavior or a specific bug. Reuse an existing scenario when possible, and skip separate tests for minor variations or inherited vanilla behavior.
- Add more only when a distinct, significant risk warrants it or the user asks for broader coverage.
- Run the smallest relevant check for the change. Save the full GameTest suite for changes that affect multiple systems or when the user requests it.
