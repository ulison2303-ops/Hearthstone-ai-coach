# AI Coach overlay requirements

- Never duplicate the native Hearthstone HUD (hero health, mana, hand size, current visible board stats). Keep these observations internal for analysis.
- Show a secrets panel only when at least one opponent secret is visibly active. Unknown active-secret status is not evidence that a secret exists. Hide when no secrets remain.
- Candidates must reflect the game format, known class, observed actions and possible generated/off-class cards. Never invent percentages or eliminate a candidate without sufficient observed evidence. Distinguish observed, inferred and unknown.
- Show C'Thun and other cumulative mechanics only when relevant to the match. Distinguish card draws, plays and resolved effects. Never count a draw or an uncertain visual event as an activation.
- Show cumulative progress, actionable tactical recommendations, opponent risk, draw probabilities and otherwise unavailable information only when relevant and supported.
- Hide counters and panels that are irrelevant or empty. Avoid obscuring the game. Do not retain stale recommendations after a state change.
- Never send screen captures or unrelated device contents to cloud services by default.
- Raw health/mana telemetry remains internal. User-visible numerical predictions require a validated model or a clearly labeled deterministic calculation.
- Initial tracker observations are insufficient to establish active secrets, secret exclusions, precise triggered-effect counts or a complete board state. These require additional recognition and tests before showing them as facts.
