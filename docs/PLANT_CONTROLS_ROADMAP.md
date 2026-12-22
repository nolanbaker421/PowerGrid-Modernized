# Plant controls roadmap

A working plan for the suggestions in GitHub #12 (plant engineering: controls, switchgear and
ship integration), written 2026-12-20 against 0.127.1. It says what each part would touch, in what
order it should be built, what it breaks, and what is deliberately left out. Versions are
targets, not promises; each phase ships on its own and the order can change.

## Where we stand

What exists today that the plan builds on:

- **Controls cabinet**: DIN-rail modules (input, output, relay, timer, contactor, voltage
  monitor, analog in and out, VFD and drive modules, PLC, HMI link) and a door of fixed cells with
  ten device kinds (e-stop, toggle, momentary, selector, pilot light, number display, speed dial,
  up and down buttons, buzzer). Every door device is one click per state change.
- **PLC**: graph programs, tag memory (`X/Y/R/AI/AO/D/E/P`, relay devices, `C/N/T/S`), device
  calls over Cat6, the Scan, the HMI with its groups and widget kinds.
- **Switchgear**: sections on a 2000 A bus with one 3-pole frame each, Switchgear Cells with
  a 9-by-9 grid of fuses, switches, contactors, starters, meters and bars, bus duct, and the
  breaker panels' frames (1 to 800 A, the same trip curve everywhere). A cell's contactors are
  all pulled by the block's redstone signal.
- **Ship support**: everything rides Sable bodies; a helm block exists already; Power Grid's
  fork exposes frequency and the rest of the AC data.
- **Computers**: every device is a ComputerCraft peripheral and an OpenComputers component.

## The phases

### Phase 1: cabinet-controlled switchgear (#12 item 1)

The cell's contactors stop being one redstone coil. Each contactor and starter in a Switchgear
Cell gets its own coil terminals (A1, A2) in the cell's splice editor, exactly like a contactor
module in a controls cabinet, plus its auxiliary contact (13, 14) and the starter's overload
contacts (95, 96, 97, 98). A cabinet output or relay module then pulls the one contactor it is
wired to. Redstone stays as a fallback: a cell with no coil wiring at all keeps today's
behaviour, so nothing existing breaks.

- Touches: `GearCellBlockEntity` circuit, `GearLayout` (terminal numbering), the splice
  editor's gear centre, the gear goggles, the guide's cell section.
- Risk: terminal count per cell grows a lot (up to 81 slots, several terminals each). The
  splice screen already scales to the window (0.127.1) but a full cell will want its own
  layout: terminals grouped per slot, collapsed until the slot is clicked.
- Size: medium. One release.

### Phase 2: how controls are operated (#12 item 2, part 1)

Hold-and-drag instead of click-to-step, on the devices that are continuous.

- **Speed dial** and a new **slider** and **rotary knob**: hold the mouse button and drag
  across the device; the value follows the drag, clicks still nudge by one step. Scroll wheel
  while hovering also steps it. Needs a client-side drag tracker (start on use, send the value
  while the button is held, release on let go) and a new payload with a float value.
- **Selector switch** and the rotary switches of phase 3: drag through positions.
- Touches: `ControlsCabinetBlock.useWithoutItem`, a new client handler on
  `InputEvent.InteractionKeyMappingTriggered` or a held-use loop, a device-value payload,
  `PanelDevice` value semantics (floats, not just ints), the HMI slider widget if we add one.
- Size: small to medium. One release, could ship together with phase 3.

### Phase 3: more control types (#12 item 3)

New door devices, each a `PanelDevice` with a model, a face texture, a tag mapping and an HMI
mirror where it makes sense:

| Device | Tags | Notes |
| --- | --- | --- |
| Rotary switch, 2 to 8 positions, latching or momentary, handle shapes and colours | `D<cell>` as position number, `D<cell>.<n>` bits | Configurable in the cell's settings |
| Key switch | as a selector | Symbolic, any key item turns it |
| Round gauge, linear gauge | reads a tag or an analog channel | Configurable range, units, colour bands; the HMI Gauge already does most of this, reuse its code |
| Slider, rotary knob | `D<cell>` as 0 to 100 | Phase 2 input method |
| Hooter (multi-tone buzzer) | `D<cell>` on and off | Distinct repeating sound per tone, three or four tones |
| Mimic lines and shapes | none | Drawn on the door between cells; see below |
| Clock | reads world time | Face only |

Mimic diagrams want a **free-layout door**: cells today are fixed positions in a row. The door
becomes a canvas (a grid of half-pixel steps) where devices are placed where you click and lines
are drawn between them; cells keep their numbers so tags do not change. Done in 0.131 with the
Mimic Marker item, in-world rather than in a screen. The HMI editor's line and shape tools are
still to come.

- Order: devices that fit the present fixed cells first (rotary and key switches, hooter,
  gauges, clock), then the free-layout door with lines and shapes, then sliders and knobs on it.
- Touches: `PanelDevice`, `CabinetLayout`, `ControlsCabinetRenderer`, `ControlsCabinetScreen`,
  `gen_controls_assets.py`, lang, `HmiLayout` for lines and shapes.
- Size: large. Two or three releases.

### Phase 4: control desks and consoles (#12 item 2, part 2)

A **Control Desk** block (a sloped desk top, one or two blocks wide, extendable in a row like the
cabinet) and a **Control Panel** (a wall or floor-standing plate) that carry the same door
devices on a free layout, and take an **HMI** set into them. Internally a desk is a controls
cabinet with no rail: the same block entity class with the module rail disabled, so everything
that works on a door (tags, PLC, HMI link, splice editor for hand-wired devices) works on a desk
with no second implementation. The HMI mounts as a device kind that occupies a rectangle on the
desk and shows a linked HMI's screen.

- Depends on phase 3's free-layout door.
- Touches: a `ControlDeskBlock` and `ControlPanelBlock` over `ControlsCabinetBlockEntity`,
  models, the desk renderer, guide.
- Size: medium once phase 3 is done.
- Done in 0.132: both blocks subclass the cabinet block and map the door frame onto their own
  face (a 22.5-degree slope, a plate two pixels further forward). The rail was kept rather than
  disabled, hidden in the pedestal and worked through the screen, because a desk with no power
  supply or I/O module would have nothing to light its lamps or read its switches. The HMI set
  into a desk is still to come. 0.135 added the row: desks and panels extend sideways through
  the cabinet's section mechanism, so a row of three is one cabinet with eighteen cells.

### Phase 5: large breakers and remote actuation (#12 items 5 and 6)

Two parts, the second usable without the first.

**Remote actuation** on what exists: every breaker frame in a switchgear section, a plug-in
breaker and (optionally) a panel main gets a **control block** with terminals in the section's
splice editor, all rated for the control voltage (120 V, or 24 V DC on a controls supply):

- Close coil (closes if charged), open coil (opens and holds open, wins over close), spring
  charging motor (runs while the spring is not charged, 2 to 3 seconds, then ready; the frame
  gains a `charged` state and a small indicator), one NO and one NC auxiliary contact, and a trip
  option chosen with the wrench: shunt trip (trip on energise) or undervoltage release (trip
  when the coil drops out, must be held).
- ComputerCraft and OpenComputers methods on the section (`powergrid_switchgear`). PLC tags
  (`Q<n>.CLOSED`, `.CHARGED`, `.TRIPPED`, `.CLOSE`, `.OPEN`) wait for sections to carry a Cat6
  jack, which the HV section brings in 5b; until then the cabinet works a breaker through its
  relay outputs on the coils and its inputs on the auxiliaries, the way a real one is wired.
- Touches: `BreakerState` (adds charged and the coil states), `SwitchgearBlockEntity` circuit
  and layout, `SwitchgearLayout` terminals, `BusDuctPlugInBreaker`, the splice editor's
  switchgear centre, goggles, the inspector's rules for control wiring.

**High-voltage switchgear**: a new full-cabinet breaker, the **HV Switchgear Section**, for 2.4
to 10 kV class buses: a draw-out breaker with the spring mechanism above, a trip unit slot that
takes an existing 3-pole frame for its setpoints (as the issue suggests, so the trip curve and
rating UI are reused and 800 A at 6.6 kV is not thrown by a toggle handle), a racked-in and
racked-out state, and the remote actuation above as standard. Bus duct of a matching HV class
or the fork's HV wire joins sections. Protective relays (overcurrent 50/51, undervoltage 27,
reverse power 32 for generators) as cabinet modules that drive the trip coil.

- Order: remote actuation first (it makes phase 1 complete: a cabinet can open and close the
  lineup), then HV sections, then protective relays.
- Size: large. Three releases.
- Done: 5a in 0.129 (actuators), 5b in 0.133 (the HV section as a subclass of the plain
  section over the same block entity: racked state, no handle, Cat6 jack, `Q<n>` PLC tags for
  every section on the network). The kV class is a nameplate matter for now: the HV bus is the
  same 2000 A bus and insulation is not modelled. 5c in 0.134: one Protective Relay module with
  a function setting (50/51, 27, 32) that watches a Q breaker over the network and fires its
  trip coil, rather than three modules wired to the coil through terminals.

### Phase 6: ships and reactors (#12 item 4, and Create: Split the Atom)

**Status (0.142.0):** the Ship Instrument Module reads the body (roll, pitch, heading, rates,
place, speed, climb) as the `SHIP` tags. The Reactor Instrument Module links to any plant block
Split the Atom's own instruments read, or to one of its System Links, and exposes every channel
and alarm of that system as `RX<n>` tags, plus `RX<n>.RAD` for the dose rate and `RX<n>.SCRAM`,
which drops a reactor's rods. Rod position is not written: Split the Atom moves rods with
Create's pistons and pulleys, so a rung drives those through a Redstone Port. Still open: a
radiation detector door device, and synchronising a turbine generator to the bus.

**Sable instrument adapter**: a **Ship Instrument Module** for the cabinet rail (or a block on
the hull) that reads the body it rides: attitude (roll, pitch, yaw), heading, altitude, speed,
vertical speed, angular rates, and exposes them as `SHIP.ROLL`, `SHIP.PITCH`, `SHIP.HDG`,
`SHIP.ALT`, `SHIP.SPD`, `SHIP.VS` tags, as HMI values and gauges, and as computer methods. The
helm already knows its body; the same companion calls give the pose and velocity. With the
Analog Output module and the existing helm this closes the loop for an autopilot in the PLC.
Flight control surfaces are Aeronautics' business; we read and we drive what Aeronautics lets
a block drive (the helm, and whatever actors it exposes).

**Create: Split the Atom** (nuclear add-on for Create, PWR reactor, radiation, 0.7.1 as of
2026-12-14). The fit is a reactor control room: the PLC runs the plant, the switchgear and
breakers feed the pumps and the turbine, the HMI shows the core. Concretely:

1. First step, before any code: read its API from the jar (block entities for the vessel, control
   rods, pumps and turbine; what is exposed as capabilities, redstone or peripherals).
2. A **Reactor Instrument Module** that reads core temperature, pressure, power output, control
   rod position, coolant flow and radiation at the block, as `RX.TEMP`, `RX.PRESS`, `RX.MW`,
   `RX.RODS`, `RX.FLOW`, `RX.RAD` tags; writes `RX.RODS` (set rod position) and `RX.SCRAM`.
3. A **radiation detector** door device and area sensor that trips an input, for alarms and
   interlocks on the fire panel's model.
4. Protective relay logic (phase 5) and the undervoltage release make a real SCRAM chain: loss
   of control voltage drops the rods.
5. If Split the Atom's turbine makes Create rotation, the AC fork's generators already turn
   that into three-phase power; the synchroscope and the breaker remote actuation then
   synchronise the turbine generator to the bus.

Everything here is optional at runtime: the modules exist only when the other mod is present,
as the AC-fork-only blocks do now.

- Size: medium for the ship adapter, unknown for the reactor until the API is read.

### Phase 7: the layout screen

A screen for laying out a console with the mouse instead of the marker: the face drawn to scale
with every section, devices dragged where they go, lines drawn by click and drag, lettering typed
in and given a size and a colour, snap to a pixel grid, undo. New devices come from a **palette**
of the device items in the player's inventory, one consumed per drop and handed back when a
device is dragged off; the marker stays for quick nudges in the world. The cap rises from six a
section to 64 a console.

- Depends on phases 3 and 4.
- Touches: `CabinetLayout` (terminal numbering for the extra cells), the cabinet entity (texts,
  cap, layout edits), a `ControlsLayoutScreen`, `ControlsPayload` (layout actions), renderer, guide.
- Size: three releases. 7a the data model (done in 0.137: 64 devices a console with the first 18
  keeping their terminal numbers, free lettering placed by a sneaking name tag and moved by the
  marker, server-side move and text edits for the screen to call). 7b the screen itself (done
  in 0.138: `ControlsLayoutScreen` off the cabinet view's Layout link, with select, line and
  text tools, a palette fed from the inventory, snap and undo). 7c polish: copying a layout
  between consoles, rotation, device sizes.

## What changes for players

- Nothing existing is removed. Phase 1 keeps redstone on unwired cells; phase 3 keeps cell
  numbers and tags; phase 5 adds terminals to sections but a section with nothing wired to them
  behaves as today.
- Saved cabinets migrate once (phase 3) from fixed cells to layout positions at the same places.
- The user guide grows a "Control room" chapter that pulls together the cabinet, desks, HMI and
  switchgear control.

## Deliberately left out, for now

- **Airship weapons and flight controls** themselves: Aeronautics' domain.
- **A SCADA or telephone**: the HMI link and the radio links already carry a cabinet's tags
  across the plant; a telephone is a Cat6 toy I would rather not maintain.
- **Breakers above 10 kV**: game balance; the fork's HV wire tops out near there.
- **Voltages of coils other than 120 V AC and 24 V DC**.

## Order and rough timeline

1. Phase 1 (cell coils) and phase 5a (remote actuation): the cabinet controls the lineup.
2. Phase 2 and the first half of phase 3 (drag input, rotary switches, gauges, hooter, clock).
3. Phase 3 second half (free-layout door, mimic lines) and phase 4 (desks and consoles).
4. Phase 5b and 5c (HV sections, protective relays).
5. Phase 7 (the layout screen), 7a first since it only changes data.
6. Phase 6 (ship instruments, then Split the Atom once its API is read).

Each step is a release on its own with its own test list in the changelog; the tester who filed
#12 is the obvious first user of each.
