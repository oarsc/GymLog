# Model and domain rules

Product-level rules about how the app behaves. These are intentional choices;
the code assumes them and the database does not enforce them.

## Instant bit blocks

- An `instant` bit continues the previous bit of the same training and the same
  variation, so an instant block never crosses variations.
- An instant bit means continuing the exercise without resting (for example
  changing the weight), not switching to a different exercise or variation.
