## 0.3.0

- Reversed chat log output order so older entries appear at the top and the most recent entry appears at the bottom above the page footer
- Changed clickable teleport and page commands in chat output from `/sp` to `/sculkprotect` to avoid command conflicts with other mods
- Added inventory and block-break drop tracking for modded `BlockEntity` containers that implement `Container` directly, including Macaw's Furniture storage blocks
- Added Supplementaries and Moonlight Lib compatibility:
  - Tracks text edits and dye, glow ink, and antique ink changes on plaques (Supplementaries Squared), sign posts, doormats, and notice boards
  - Tracks pixel edits on blackboards and text edits on speaker blocks
  - Tracks direct item placement and removal on `ItemDisplayTile` blocks (item shelves, pedestals, notice boards, statues, urns, hourglasses, jars, flower boxes, doormats, and book piles)
