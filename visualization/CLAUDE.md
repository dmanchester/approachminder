## Verifying changes

Before presenting or committing a change under `visualization/`, run both
of these from `visualization/`, and make sure they pass:

- `npm run check` (svelte-check, tsc, ESLint, Prettier)
- `npm run test` (Vitest)

## Comments

In TypeScript and Svelte files under `visualization/`:

- Wrap comments at 120 columns, filling each line before wrapping.
  (Prettier wraps code at 80 columns but leaves comments alone.)
  Leave a long URL unwrapped.
- Refer to variables, parameters, properties and functions by their
  bare names, without quotes or backticks (e.g., "If positionTemplates
  is empty"). Use double quotes only for literal values and code
  snippets (e.g., returns "null").
- When the description of a JSDoc block tag (@param, @returns, @throws,
  etc.) runs onto more lines, indent them to start where the description's
  first line starts. (@example is an exception: its content is code.)

## "No value"

Use undefined for "no value". Use null only in types that describe
JSON (e.g., TrajectoryCollectionData), since JSON has no undefined, and
convert it to undefined when building objects from them.
