# Mini Chaos — Menu Cleanup

This update removes the three visible ability entries from the Chaos Orb selector:
- Meteor Rain
- Celestial Judgment
- Eclipse Howl

The selector now shows exactly three empty future-ability slots. No replacement ability was added.
The old implementation files are retained but the server-side selector rejects all ability IDs; stale selections are cleared, so these powers cannot be triggered from this menu. Other project systems and resources were not intentionally changed.

Build status: not run in this environment because Gradle is not installed. JSON language files were parsed successfully and the source layout was inspected.
