# Vale Totems Log Tracker

RuneLite plugin for the **Vale Totems** Fletching minigame. It tracks how many totems you have built in your current run versus how many raw logs you have left, helping prevent accidentally fletching the logs needed to construct remaining totem bases.

## Features

- **Run Progress & Log Tracking**
  - Displays a compact overlay showing **Totems Used**, **Totems Left**, and **Logs Left** for your current loop (default 8 totems).
  - Automatically increments progress as each totem base is built and resets back to `0` when you open a bank or deposit box.

- **Over-Fletching Protection**
  - **Mid-Fletch Alert**: Triggers a notification (with screen flash and sound enabled while focused by default) the moment `Make-All` fletching brings your remaining logs down to your remaining totems, reminding you to stop before cutting into reserved logs.
  - **Knife-on-Log Guard**: Optionally blocks using a knife on logs in your inventory once `Logs Left <= Totems Left`.

- **Reserved Log Outlines**
  - Highlights the bottom-most logs in your inventory that are reserved for remaining totems.
  - Automatically hides inventory outlines whenever your Log Basket already holds enough logs to cover all remaining totems.

## Controls & Commands

- **Overlay Menu (`Shift + Right-Click` on the overlay panel)**:
  - `Reset Run` — Reset `Totems Used` to `0`.
  - `+1 Totem Used` / `-1 Totem Used` — Manually adjust the current run count.
  - `Clear Basket` — Clear the tracked Log Basket count.
- **Chat Command**:
  - `::totemreset` — Reset `Totems Used` to `0`.
