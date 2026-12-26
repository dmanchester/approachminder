# Commit messages

- Record AI involvement with a `Co-Authored-By` trailer that names the specific AI model, e.g. `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- Don't add "(AI-assisted)" to commit titles.

# Roadmap

`ROADMAP.md` is the project's prioritized to-do list. It has a **Planned work** table, where row order is priority and the top rows are in progress, and an unranked **Backlog** section. Items needing detail link to a file in `roadmap/`.

- When a session's work completes a roadmap item, the commit that completes it also deletes the item's row (and its `roadmap/` detail file, if any). The roadmap keeps no record of completed items: completion shows up in the project itself (for example, an updated visualization or README) and in the commit history.
- If an item spans several sessions, write the decisions and next steps into its detail file before the session ends.
- Add new ideas that come up during work to the **Backlog**. Don't reorder **Planned work** without the developer's say-so.
