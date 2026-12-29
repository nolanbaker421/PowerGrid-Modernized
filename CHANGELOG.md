# Changelog

Every release of PowerGrid: Modernized, newest first. Versions follow the jar name,
`powergrid-modernized-mc1.21.1-<version>.jar`. The user guide in `docs/USER_GUIDE.md` describes
each feature in full; this file says what changed and when.

## 0.151.0 — 2026-12-28

### Fixed
- A Number Display taken off *terminals* in the cabinet view could not be put back on them, and
  a Gauge or Bar Gauge had no `<` `>` at all. Every door device but the clock now has them.

### Changed
- **The cabinet view lays the wires.** The `<` `>` beside a door device no longer switch it
  between a channel and its terminals: they pick a channel and the cabinet lays the splices
  that put the device on it, the way you would by hand. A button goes from the supply's `+`
  through its `1` and `2` into the input channel, and the module's `COM` goes to the supply's
  `-` if nothing is on it yet; a selector's or rotary's second contact takes the next channel;
  a light goes from the output channel through `A1` and `A2` to `-`; a dial sits across `+` and
  `-` with `W` on the analog input, or across a drive's `+10` and `COM` with `W` on `AI`; a
  button on a drive takes its `+24` and `DI` pin; a display goes across an analog output's
  channel and `COM`. Picking another channel moves the splices; picking *not wired* takes them
  off. The wires are real: they show in the splice view and run through the ducts, and cutting
  them there unwires the device, which the view then reports. The name beside the arrows reads
  what the splices say, so a device you wired by hand onto a channel shows that channel too.
  A display still on an analog output channel from before keeps it until you touch its arrows,
  which lay the splices and make it a voltmeter (10 V full scale, so set its scale with a
  wrench if the program writes big numbers).
  Needs testing: on a button, step to an input channel and see the three splices appear in the
  splice view and the wire run through the ducts; step to *not wired* and see them go; splice a
  light by hand to an output channel and see the view name that channel; cut one of its splices
  and see the view fall back to *terminals A1, A2*; on a gauge, step to an analog output channel
  and see `+` and `-` land on the channel and COM.

## 0.150.1 — 2026-12-28

### Fixed
- 0.150.0 crashed on loading a world: the cabinet's first circuit build runs before its PLC
  records exist. Needs testing: the world loads and the controls cabinets in it work.

## 0.150.0 — 2026-12-28

### Added
- **Module IDs.** Every module on the rail has an ID, 1 to 99, set in the cabinet view with the
  `<` `>` beside it (shift steps by ten). The ID is the number in the module's tags: `X3.1` is
  channel 1 of the input module whose ID is 3, `K3` the contactor with ID 3, `V3.RUN` the drive
  with ID 3, wherever on the rail each sits. A module's ID is its slot number until you change
  it, so every existing program still names what it did. Two modules of one kind with the same
  ID: the lower slot answers, and the cabinet view says so in orange. The Scan screen and the
  splice view's module tooltips show the IDs. ComputerCraft: `getIds()` lists slot to ID and
  `getSlot(id)` finds a slot.
- **The bus wire.** The PLC and the modules it runs over a bus (input, output, relay, analog in
  and out, VFD and drive modules, the ship and reactor instruments) each have **IN** and **OUT**
  terminals at the end of their bottom row. Splice the PLC's OUT to a module's IN, that module's
  OUT to the next one's IN, and so on: the wire is drawn and routed through the ducts like any
  other, in its own teal. A PLC runs only the modules chained to its bus, and a module on no
  bus answers no PLC. Until a cabinet has any bus wire spliced at all, every PLC runs every
  module, so nothing you built changes until you start wiring the bus; the PLC's row in the
  cabinet view says which of the three states it is in and how many modules it has. Contactors,
  relays, timers and monitors have no bus terminals: every PLC can see and drive them, as the
  rungs can. Computers, HMIs and the rungs see every module whatever the bus.
- **More than one PLC.** Each PLC module has its own program, opened with its own Program
  button, and its own power sense, error and live values. Two PLCs on one rail each run their
  chain; two PLCs chained to the same modules both run them. A program stays with its PLC: take
  the module off the rail and the program waits for the next PLC fitted, so a PLC moved along
  the rail keeps what it had. A cabinet's old single program becomes its first PLC's.
- **Displays and gauges wired by hand.** The Number Display, Gauge and Bar Gauge have `+` and
  `-` on their cells and are wired by hand like every other device: a voltmeter across the two,
  showing the volts, scaled so its full scale is 10 V (a wrench on a gauge cycles the full
  scale as before; a wrench on a display now does too, 10, 100, 1000 or 10000 at 10 V, 10 being
  volts as they are). Splice `+` to an analog output's channel and `-` to its COM and the number
  the program writes crosses as volts; splice it to a transformer's secondary or a meter and it
  reads that. A display may still be put on an analog output channel in its settings instead,
  which shows the written number itself, and displays already on a channel stay there.
  Needs testing: fit two PLCs, give each a program, splice PLC 1's OUT to one input module's
  IN and PLC 2's OUT to another's, and see each program read only its own module (the other's
  tag shows NaN in the editor); cut the bus wires and see both PLCs run everything again; set
  an input module's ID to 7 and read `X7.1`; place a Number Display, splice its `+` and `-`
  across `AO` channel 1 and COM, write `AO1.1 = 12` and see 12 on the display, then wrench it
  to 100 and see 120; take a PLC off the rail, fit it in another slot and see its program there;
  see the bus wire in teal in the ducts with cutters in hand.

### Changed
- Tags name modules by ID, not slot; the two agree until an ID is changed.
- A new Number Display, Gauge or Bar Gauge starts wired by hand; the cabinet view still offers
  the analog output channels.

## 0.149.0 — 2026-12-28

### Fixed
- **Door wires stay on their own section.** A hand-wired device on an extension's door ran its
  wire the whole height of the door up to one loom on the head. Each section now has a loom of
  its own on the hinge, at the height of the middle duct every section starts with, and a door
  device's wire runs along its door to the trunk on the hinge edge, along the trunk only as far
  as its own section's loom, and into it. The long loom is gone; a loom appears on a section
  only while its door carries wires.

### Added
- **Door wires go through the ducts.** On the box's side of the hinge a door wire comes out of
  the loom, runs just inside the hinge wall and in to the duct beside it, the one at the loom's
  height if there is one, else up or down the wall to the nearest duct of the section that
  reaches the wall, and dives into its lane; from there its run to the module terminal, knockout
  or other door device it is spliced to follows the ducts like any other, so a start button
  wired to an input channel shows the whole run from the button to the module. With no duct that
  reaches the hinge wall the wire ends in a stub inside the wall.
  Needs testing: hand-wire a button on the head's door to an input module and, with the door
  open, see the wire run along the door to the hinge, into a short loom at mid-height, and (with
  cutters in hand) out of the loom along the middle duct to the module's tail; wire a device on
  an extension's door and see its own loom on that section with no wire climbing to the head;
  move the middle duct down with the Plate tab and see the wire step down the wall to it; take
  the only duct that reaches the hinge wall away and see the wire end in a stub.

## 0.148.0 — 2026-12-28

### Added
- **Wires run through the ducts.** A splice whose two ends both reach a duct now shows its whole
  run: from the one tail along the duct's centre line, round every junction with the next duct
  on the way (a T, a corner, two ducts side by side, or down through the wall into an extension
  where a duct ends at the floor and another starts at the roof below it), and out to the other
  tail. Each wire takes one of sixteen lanes across and deep in the trough, so a bundle reads as
  a bundle. Ducts that do not join carry no run between them; lay one that connects them. The
  ducts are drawn as troughs now, a back and four walls under a slotted lid, and the lid comes
  off for a viewer who sees through it: Engineer's Goggles with the wall view on, or wire
  cutters in either hand. The layout screen's Plate tab draws the ducts open with the runs
  inside, so a rail or duct can be laid where the wiring wants it.
- A knockout's tail on the roof now drops into the duct under it when one lies there, and a
  side knockout's tail runs in to the duct beside it, so pulled conductors join the runs too.
  Needs testing: splice a supply's L to a top knockout's conductor and see, with cutters in
  hand, the run along the middle duct from under the supply to the knockout's drop; splice two
  modules on different rails and see the run take the vertical duct between their ducts (lay one
  with the Plate tab if there is none); put a duct at the floor of the head and one at the roof
  of an extension, splice across, and see the run pass the wall; take the cutters away and see
  the lids back on; open the Plate tab and see the runs in the open troughs.

### Changed
- Wire tails that find no duct run to the wall as before; nothing else about the tails changed.

## 0.147.0 — 2026-12-28

### Added
- **Lay out the inside of the cabinet.** The layout screen has a second tab, **Plate**, on a
  cabinet (a desk or a panel has no plate to see): the orange mounting plate of every section
  drawn to scale with its DIN rails, wiring ducts and modules as the open cabinet shows them.
  **Rail** lays a DIN rail by press and drag sideways, **Duct** lays a wiring duct by press and
  drag across or up and down, and **Select** moves a rail or a duct (a rail carries its modules
  with it), stretches either by a handle at its end once it is selected, and drags a module
  along its rail or onto another; Delete takes the selection off, a rail only once it is empty;
  the arrow keys nudge; Ctrl+Z undoes. The palette lists the module items in your inventory:
  drag one onto a rail and it clips on there, one item used, in the lowest free slot number;
  drag a module well off the plate and it goes back into your inventory. Nothing may overlap,
  leave the plate or cross a section's wall, and a module must stand on a rail; the cabinet says
  why when it refuses. Every cabinet starts with the two rails and two ducts it always had, and
  a cabinet from an earlier version gets them with its modules where they stood. An extension
  added later brings its own default rails and ducts; one taken away takes its rails, ducts and
  modules with it.
- The wiring tails now leave each module for the nearest duct above or below it in the
  cabinet's own layout, and a bottom knockout's tail rises into whatever duct lies over it, so
  the ducts you lay are the ones the wires drop into. With no duct that way a tail runs to the
  wall.
- A module clicked onto the open cabinet clips onto the rail under the click, centred where you
  clicked to the half pixel; through a shut door it takes the first clear place, rails from the
  top down. Wire cutters and accessories find the module under the click wherever it stands.
  Needs testing: open the layout screen on a cabinet and switch to Plate; drag a rail down and
  see its modules ride along in the world; drag an end to shorten it; lay a new rail and duct
  and drag a module from the palette onto the rail; try to drop one off a rail and over a duct
  and read the refusals; Delete an empty rail and an occupied one; a cabinet saved before this
  version still shows its modules where they were; add an extension and see its rails and ducts
  appear; splice a module on a rail you moved and see its tail drop into the nearest duct.

### Changed
- **Toggle Button** is a push button that stays in again, with a grey collar round its bezel to
  tell it from the momentary, instead of the bat lever of 0.144.0.
- The DIN rails and wiring ducts come out of the cabinet's block model; the renderer draws them
  from the layout, with slotted lids and a slotted rail crown, and the two textures they used
  are gone. The rails sit a tenth of a pixel higher than the model had them.
- A drive still takes two slot numbers side by side on a row of the splice editor; the slots are
  numbers now, not places, and a module takes the lowest free one whatever rail it stands on.

### Fixed
- The layout screen's palette showed only the seven device kinds that fit and had no way to the
  rest. It scrolls with the mouse wheel and shows a scrollbar when there is more than fits.

## 0.146.0 — 2026-12-28

### Added
- **Wiring you can see.** A cabinet with its door open now shows the wires of the splices it
  really has. From every spliced module terminal a tail leaves its row: the upper rail's top
  terminals run up into the roof, everything else drops or rises into the duct beside its row and
  dives in. A splice onto a pulled conductor shows a tail of that conductor's colour coming in at
  its knockout: down from the roof, up out of the floor into the bottom duct, or in from a side.
  A hand-wired door device runs a wire across the back of the door to a trunk down the hinge
  edge, and a black loom appears between the hinge knuckles once the door carries any. Wires take
  the pulled conductor's colour where there is one, else the colour the splice editor gives the
  terminal they leave (L black, N white, + red, I/O aqua, analog green, relay contacts gold and
  yellow, device pins violet, lamps amber). The runs inside the ducts are not drawn. The wiring is
  built once per change of the splices or the fit-out and kept client side; nothing is saved.
- A module's terminal screws are now one per real terminal, where the splice editor shows them,
  so the wires leave the screws they are spliced to.
  Needs testing: splice a supply's L and N to a conduit's hot and neutral and see black and white
  tails from the top knockout and the supply's top screws; splice + and - to an input module and
  see red and black drop into the middle duct from the supply and rise into it from the module;
  hand-wire a door button and see its wire across the door's back to the hinge and the loom
  appear; a cabinet with an extension shows its lower section's tails in the right place; a
  cabinet with no splices shows no wires and no loom.

## 0.145.0 — 2026-12-28

### Changed
- **Rail modules with printed faces.** Every module on a cabinet rail now wears a face of its
  own: terminal strips top and bottom with the screws standing off them, its colour band, its
  name in print (PSU, DI8, DO8, RLY, VFD, PLC, AI4, AO4, K, CR, TR, VM, DRIVE, PR, NAV, RX), the
  dark status window the light shows in, and a detail that says what it is: a voltage knob on the
  supply, eight channel lamps on the I/O modules, a contact symbol on the relays, a display on the
  PLC, VFD, drive, monitor and protective relay with RUN and TRIP lamps, three poles on the
  contactor, a dial on the timer, a compass on the ship instrument and a trefoil on the reactor
  instrument. A contactor with an overload relay fitted shows it clipped underneath, with its blue
  reset button and amps dial. The faces are 16 by 32 textures from the generator, in
  `textures/block/module_face`.
  Needs testing: each module on a rail reads its name the right way round (not mirrored) with the
  band at the top; the status light sits in the window on the supply, PLC, VFD, drive, relays,
  monitor and protective relay; a contactor's overload block appears when one is fitted and the
  fault light goes red when it trips; the drive's two-slot face is not stretched or doubled.

## 0.144.0 — 2026-12-28

### Changed
- **Door devices as panel hardware.** Every device on a door, desk or panel is redrawn as 22 mm
  gear: round black bezels and chrome rings built from twelve-sided prisms, a domed cap on the
  push buttons and arrow buttons that sinks when pressed, a domed lens on the pilot light that
  brightens when lit, a bat lever on the toggle that tips up when on, a yellow collar and black
  ring under the E-stop's mushroom head, a pointer knob over tick marks on the selector, speed
  dial, rotary knob and rotary switch, a chrome barrel on the key switch with a green light when
  turned, a cream meter face with a red needle, major and minor ticks and a hub on the round
  gauge, the same face with twelve marks on the clock, and recessed dark windows on the number
  display, slider and linear gauge. A labelled device now carries a cream legend plate with dark
  lettering under it instead of bare white text. The layout screen draws the same hardware.
  Clicks, cells, rotation and sizes are unchanged.
  Needs testing: each device reads right on a door and in the layout screen, the toggle lever
  tips the right way, a pilot light lit in the dark glows, a pressed button sinks, a label sits
  on a plate under its device and is clipped to the cell; a quarter-turned or 2x device still
  draws whole; nothing shows see-through faces (a bezel or cap missing its front means the
  prism's winding is backwards and I need a screenshot).

## 0.143.0 — 2026-12-28

### Changed
- **The consoles' look.** The controls cabinet, its extensions, the control desk and the control
  panel are now cream painted steel with a black trim stripe round the door, slab or plate, a
  dark handle on its escutcheon and hinge knuckles on the cabinet's shell. Behind an open door
  there is an orange perforated mounting plate, grey DIN rails and a slotted wiring duct under
  each row, all part of the block model now rather than drawn by the renderer; the modules on the
  rails are light grey with rows of terminal screws top and bottom under their colour band. The
  door shows a stiffener frame round its back when it stands open. The layout screen's face is
  skinned in the same paint with the stripe, over a fainter grid. Nothing about layouts,
  modules, tags or saved cabinets changes.
  Needs testing: a cabinet with the door open shows the plate, both rails and both ducts behind
  the modules, and an extension under it the same a block lower; the closed door, a desk's slab
  and a panel's plate are cream with the stripe; the door swings on the knuckles at the viewer's
  left; the cabinet item and the door item in hand; the layout screen's face matches the door and
  devices still drop where the mouse is.

## 0.142.0 — 2026-12-21

### Added
- **Ship Instrument Module** (plan phase 6, GitHub #12). A rail module that reads the Create
  Aeronautics or Sable body the console rides: `SHIP` 1 on a body, `SHIP.HDG` heading (0 north,
  90 east), `SHIP.PITCH` and `SHIP.ROLL` in degrees, `SHIP.HDGRATE`, `SHIP.PITCHRATE` and
  `SHIP.ROLLRATE` in degrees a second, `SHIP.X`, `SHIP.Y` (`SHIP.ALT`), `SHIP.Z`, `SHIP.SPD` over
  the ground and `SHIP.VS`, metres a second. The console's back points to the bow. Readable from
  rungs, Lua blocks, the HMI and the computers' `readTag`. Off a body it reads level and still.
- **Reactor Instrument Module**, for **Create: Split the Atom** (optional; the module says so
  without it). Sneak-click the item on a reactor vessel, steam generator, turbine, pressuriser,
  pump, condenser, cooling tower, generator, accumulator, reinforced pipe, fuel rod, control rod
  guide or a System Link to link it, then fit it. `RX<slot>` is 1 while the link answers; every
  channel and alarm of that system is a tag by its name (`RX1.CORE_TEMPERATURE`,
  `RX1.ROD_INSERTION`, `RX1.HIGH_PRESSURE`, ...), with `TEMP`, `PRESS`, `RODS`, `FLOW`, `POWER`,
  `LEVEL` and `RPM` as short names for whichever the system has; `RX1.FAULT`, `RX1.KIND`,
  `RX1.ALARM`, `RX1.RAD` (dose rate in grays an hour at the link, or at the cabinet when
  unlinked) and `RX1.SCRAM`, which drops every control rod of a linked reactor when written 1.
  The cabinet's Scan lists what the link has right now. The module keeps its link when taken off
  the rail.
  Needs testing: on an Aeronautics airship, `SHIP.HDG` follows the compass and `SHIP.ROLL` tips
  the right way in a bank; off a body `SHIP` reads 0 and the rest 0 or the block's position; an
  HMI gauge on `SHIP.ALT`; with Split the Atom installed, link to a vessel and read
  `RX1.CORE_TEMPERATURE` in the Scan, write `RX1.SCRAM` from a rung and watch the rods drop;
  link to a turbine and a pump; the item's tooltip shows the link and the module dropped by
  cutters keeps it; without Split the Atom the item says the mod is missing when sneak-clicked
  and reads NaN; old worlds load.

## 0.141.0 — 2026-12-21

### Added
- **Devices turn and change size on a console** (layout phase 7c). The layout screen has a
  second row of buttons: **Rotate** (or R) turns the selected device a quarter clockwise, **Size**
  (or + and -) steps it through 0.6, 1, 1.5 and 2 times its usual size, and a device that no
  longer fits at the edge moves in. Clicks, the marker and the splice editor follow the new
  footprint. Both are saved with the console and shown on the face.
- **Copy a layout between consoles.** **Copy** in the layout screen takes the whole face, devices
  with their places, turns, sizes, labels and colours, lettering and lines, to a clipboard kept
  for the session; **Paste** on another console's layout screen lays it over that console:
  lettering and lines replace what was there, each copied device moves the one of its kind the
  console already has (the same `D` number first) or is fitted from your inventory, and one you
  have none of is left out. The message after the paste counts each.
  Needs testing: a turned toggle, gauge and E-stop draw turned on the door and in the screen and
  still click; a size-2 device at the edge moves in and a size-0.6 one is hit where it is drawn;
  Ctrl+Z undoes a turn and a size step; copy a desk layout and paste it onto an empty desk with
  the devices in your inventory, then onto one that already has some of them; an old world's
  consoles load unchanged.

### Fixed
- **Cable tray joins round an outer corner** (reported on Discord). A run along a ledge and a tray
  on the ledge's face below and beyond the edge are diagonal to each other and never joined; now
  they do, one of them drawing the bend across the edge, and Cat6 pulls through the corner along
  both surfaces. The block beyond the edge has to be open for the bend to pass. Inside corners and
  trays hung off a floor tray's side are as before.
  Needs testing: a floor tray at a ledge's edge and a tray placed on the ledge's face below join
  with a bend, from either placing order; breaking either breaks the join; placing a solid block
  in the gap beyond the edge breaks it too; Cat6 routed through a run with the corner lands on
  both surfaces; a wall-to-wall outer corner round a pillar edge joins the same way; old tray
  runs load unchanged.

## 0.140.0 — 2026-12-20

### Added
- **Knockouts on every section of a row.** A desk or panel placed as the next section of a row
  now carries its own four knockouts on the back (top, on a panel) and four underneath, like a
  cabinet extension does, so conduit can come into the console anywhere along it. The section
  that ends the row carries the PLC port and the two knockouts beside it, which on a joined
  head sat buried inside the joint; the PC jack and its two knockouts stay on the head's left
  side. All of it belongs to the head, as before: one cabinet, one splice editor, one PLC.

### Fixed
- A Control Panel's plate stopped two pixels short of the far end of a row, leaving the last
  section's enclosure edge bare.
- A row's sections had the head's narrow outline (two pixels in from each side) rather than
  their own full-width body.
  Needs testing: the plate runs to the end of a panel row with no bare strip; conduit lands on
  a second section's top or bottom knockout and its pull shows in the head's editor; the PLC
  port on the last section takes a Cat6 and CONTROLS is lettered beside it; a Cat6 already on
  a joined head's PLC port moves to the end section when the world loads; breaking the end
  section moves the port back to the one before it; a desk row the same; a cabinet with
  extensions below is unchanged; old worlds load.

## 0.139.0 — 2026-12-20

### Added
- **Every switchgear section has the Cat6 jack.** The plain section now carries the jack low on
  its door that only the HV section had, so a 480 V lineup gets `Q` tags, a Protective Relay and
  an HMI the same way. Its recipe takes a network jack at the bottom. Racking stays an HV thing.

### Fixed
- **Lettering, mimic lines and device labels on a desk were inside the slab.** The desk's door
  plane sat on the underside of its sloped slab, so flat things drawn a fraction in front of the
  door were buried while raised device caps poked through. The plane is now the slab's top;
  devices sit on it instead of being sunk into it.
- A name tag or the label maker used on a desk's slab was ignored (only the pedestal's front
  counted as the door), as was the door item; the slab is the desk's face for both now.
  Needs testing: text placed on a desk from the layout screen or with a sneaking name tag shows
  on the slab; a mimic line on a desk shows; a device label under a desk button shows; buttons
  still sit at the right height on the slab; a plain switchgear section takes a Cat6 and shows up
  as `Q1` in a cabinet's tag list; an old world's plain sections still load (the jack terminal
  existed before, hidden).

## 0.138.0 — 2026-12-20

### Added
- **The console layout screen** (roadmap phase 7b). The cabinet view of a controls cabinet,
  desk or panel has a **Layout** link beside "List view": the face drawn to scale with every
  section, laid out with the mouse. Select drags devices and lettering where they go, with
  arrow-key nudging, Delete and Ctrl+Z undo; drag a device well off the face to take it back
  into your inventory. Line draws mimic lines by press and drag in the toolbar colour, and a
  right-click rubs one out. Text letters the face in three sizes and eight colours, and a
  right-click on lettering edits it. Snap holds positions to half or whole pixels. The palette
  on the right lists the device items in your inventory; drag one onto the face to fit it there,
  one item used per drop, exactly as if it had been clicked on. The marker still works in the
  world for quick nudges.
  Needs testing: the screen opens from the Layout link on a cabinet, a desk and a three-wide
  desk row; devices, lines and lettering appear where the world shows them and the right way up
  and round (viewer's left is left); dragging a device moves it in the world on release; a
  palette drop fits a device and takes one item; dragging off the face returns the item; the
  line tool draws, right-click removes; text tool, edit and sizes; snap; undo of each kind;
  that text is visible in the screen (it is drawn with the world routines under a GUI pose).

## 0.137.0 — 2026-12-20

### Added
- **64 devices a console.** A controls cabinet, desk or panel now holds up to 64 devices wherever
  they sit on its face, instead of six a section; device numbers run `D1` to `D64`. The first
  18 keep the terminal numbers they had, so hand-wired devices in existing worlds stay wired.
  Devices on a section that is broken off come off with it, as before.
- **Lettering on the face.** Sneak with a renamed name tag (or the label maker) on a cabinet
  door, desk or panel and its words go on where you clicked: white, or the colour of a Mimic
  Marker held in the other hand. The marker picks lettering up and moves it like a device, and
  a sneak-click on it rubs it out. Up to 64 texts of 32 characters a console. This is the first
  part of the layout screen (roadmap phase 7); the screen that edits size and colour comes next.

### Changed
- The cabinet screen names devices by their number (`D7`) rather than by the old grid place
  ("Ext 1: top left"), which meant nothing once devices moved freely.
  Needs testing: an old world's cabinet still shows its devices where they were and a hand-wired
  device still works; a seventh device goes on a one-section cabinet; a sneaking name tag letters
  the face and the marker moves and removes it; a desk row of three takes more than eighteen
  devices; breaking an extension removes the devices and text that sat on it; the splice editor's
  door row grows to show a device numbered past the sections' six.

## 0.136.0 — 2026-12-20

### Added
- **Switchgear sections stack.** A Switchgear Section (plain or HV) placed on top of one facing
  the same way is the next compartment of that vertical section, up to three high: the cabinets
  run together with the knockouts between them gone, hidden bus bars join the compartment's bus
  to the one below, and each compartment keeps its own breaker, load terminals and door, like
  the two-high and four-high cubicles of real gear. Goggles count every compartment in the
  lineup, `getInfo()` reports `compartment` (1 at the top), and a controls cabinet numbers `Q`
  tags along the row and then top to bottom within a vertical section.

### Fixed
- **Sneak-click steps a device back.** A sneak-click on a dial, slider or knob turns it down a
  step, and on a selector or rotary switch goes to the previous position; a quick click still
  steps it up, drag and the scroll wheel still work both ways. Before, sneaking anywhere on the
  face opened the cabinet screen, so a slider could only be turned down by dragging or
  scrolling.
- The HV section's Cat6 jack no longer shows up as a splice point in the splice editor while a
  breaker is in the door.
  Needs testing: two stacked sections read as one lineup in goggles and the upper one's breaker
  carries current from a feed on the lower one's bus; the joint has no knockouts and no edge line;
  a fourth compartment is refused with a message; breaking the middle of three leaves the other
  two as separate lineups and their knockouts reappear; a plain section on an HV section stays
  separate; the PLC tag list numbers a two-high pair top first; the old row-only lineups look
  and work as before.

## 0.135.0 — 2026-12-20

### Added
- **Desks and panels join into one console** (roadmap phase 4, the part 0.132 left out). A
  Control Desk placed beside a desk on its right as you face it, facing the same way, becomes
  the next section of that desk: the pedestal runs through, the console gains six device
  numbers and six hidden rail slots per block up to three wide, mimic lines run across the
  row, and the head's knockouts and jacks serve all of it. Control Panels join the same way.
  Breaking a section drops a desk and takes the sections beyond it.

### Fixed
- The Mimic Marker now works on a desk's slope (it only answered on a vertical face before)
  and on any section of a console.
  Needs testing: two desks in a row read as one pedestal and goggles say one cabinet; a device
  on the second desk gets number 7 and its tag works in the PLC; a line drawn from a device on
  the head to one on the extension; the marker picks up a device on the slope; breaking the
  middle of three drops the third; a desk placed on the left stays separate; a panel row on a
  wall; the vertical cabinet still takes its extensions below.

## 0.134.1 — 2026-12-20

### Fixed
- **Crash placing an HV Switchgear Section** ("suffix 'pole' not found in any resistance
  providers"): the new block had no entry in the resistance tables. The Control Desk and
  Control Panel had the same gap for their contact and thermal entries and would have crashed
  once a module with contacts went on; all three are registered now.
  Needs testing: place an HV section; put a contactor on a desk.

## 0.134.0 — 2026-12-20

### Added
- **Protective Relay** module (GitHub #12, item 6; roadmap phase 5c). One rail module, tag
  `PR<slot>`, set in the cabinet's screen to **50/51 overcurrent** (inverse time), **27
  undervoltage** or **32 reverse power**, watching the switchgear section `Q<n>` it is pointed
  at over the network and firing that breaker's trip coil after its delay; stays tripped until
  reset in the screen or by `PR<slot>.RESET`. Tags `PR<slot>`/`.TRIP`, `.PICKUP`, `.VALUE`,
  `.SET`, `.UNIT`, `.FUNCTION`. Needs the control bus live.
- **Switchgear readings.** Every section now reads bus L1 volts and the real power through
  its breaker: `getVoltage()`, `getPower()`, `volts` and `kw` in `getInfo()`, and the PLC tags
  `Q<n>.V` and `Q<n>.KW`.
  Needs testing: a relay on a cabinet with a power supply, pointed at Q1 with a 50/51 pickup
  below the load current, trips the section after its delay and the breaker shows tripped;
  twice the pickup trips in about a quarter of the delay; a 27 relay does not trip on a dead
  bus; a 32 relay with a generator on the load side trips when it exports; Reset in the screen
  clears it; the relay does nothing with the cabinet unpowered; `getPower()` reads positive
  bus-to-load on a plain feeder; the old 0.133 switchgear circuit still carries current after
  the update (L1 now runs through a wattmeter shunt).

## 0.133.0 — 2026-12-20

### Added
- **HV Switchgear Section** (GitHub #12, item 5; roadmap phase 5b). A darker section for 2.4 to
  10 kV class buses with a **draw-out breaker**: the 3-pole frame in the door is its trip unit,
  it goes in racked out, an empty hand racks it in (charging the spring by hand) or out while
  it is open, and only the coils, a computer or a PLC close and open it. A **Cat6 jack** low on
  the door puts it on the controls network. HV sections join buses with HV sections only.
  Computers gain `isRackedIn()`, `rackIn()`, `rackOut()`, the `racked_out` state and `hv`,
  `racked` in `getInfo()`.
- **PLC `Q<n>` breaker tags.** A controls cabinet lists every switchgear section on its network
  in position order: `Q1`/`Q1.CLOSED`, `.OPEN`, `.TRIPPED`, `.CHARGED`, `.RACKED`, `.LOCKED`,
  `.A`, `.RATING` to read, `.CLOSE`, `.OPEN`, `.RACK` to write.
  Needs testing: a frame installs racked out and the poles carry nothing until racked in; rack
  in, close from a controls cabinet's `Q1.CLOSE` rung and open with `Q1.OPEN`; a racked-in
  breaker refuses to pull; Cat6 lands on the door jack and the cabinet's tag list shows `Q1`;
  an HV section beside a plain one does not share its bus; the drawn-out breaker sits back in
  the door; CC `rackIn()` on a closed breaker returns false.

## 0.132.0 — 2026-12-20

### Added
- **Control Desk and Control Panel** (GitHub #12, item 2; roadmap phase 4). A desk on the floor
  with its devices on a top sloped 22.5 degrees, and a shallow wall plate, both the controls
  cabinet inside: same devices, Mimic Marker layout, tags, PLC, HMI link and screen. The face is
  fixed (no door item), the rail is hidden in the pedestal or behind the plate and worked
  through the screen (a module right-clicked on takes the first free slot, sneaking cutters take
  the last off), knockouts and jacks sit low on the desk, and neither takes extensions.
  Needs testing: devices mount where clicked on the slope and from the front edge; drag a
  slider and knob on the desk; mimic lines on the desk; a power supply and I/O module go on via
  right-click and show in the screen; sneaking cutters remove a module; the door item is
  refused; extensions are refused under a desk or panel; a Cat6 lands on the desk's low jacks;
  the slab model lines up with the drawn devices in all four facings.

## 0.131.0 — 2026-12-20

### Added
- **Free door layout and mimic lines** (GitHub #12, item 3; roadmap phase 3b). A device now
  mounts wherever the door is clicked, in the lowest free cell number so its `D` tag is
  unchanged, and the new **Mimic Marker** item (a dye, a nugget and paper) lays the door out:
  click a device to pick it up and click where it goes; click two empty spots to draw a line
  between them in the marker's colour (right-click in the air cycles eight colours); sneak-click
  a line to rub it out or to put down what was picked up. Lines run anywhere on the door, across
  extension sections, up to 96 a cabinet. Doors laid out before this keep their devices where
  they were.
  Needs testing: a new device lands where clicked and takes the lowest free number; moving a
  device with the marker and clicking it afterwards still works it; a line drawn, in another
  colour, and rubbed out; lines on a cabinet with extensions below; an old cabinet's devices
  stay on their grid after the update; the marker on the door with the door open does nothing.

## 0.130.0 — 2026-12-20

### Added
- **Hold and drag on door controls** (GitHub #12, item 2; roadmap phase 2). The speed dial, the
  selector switch and the new devices below are worked by holding the use key and moving the
  crosshair across the door (up and down for the slider), on a cabinet door or a control station;
  a quick click still steps them, and the scroll wheel over one with an empty hand steps them
  too. The client tracks the drag and sends the value; the server only ever hears a step or a
  value.
- **New door devices** (GitHub #12, item 3; roadmap phase 3a), for the cabinet door and the
  control station alike: **Slider** and **Rotary Knob** (0 to 100 %, wired like the speed dial,
  the knob in steps of five), **Rotary Switch** (2 to 8 positions, a wrench on it cycles the
  count and sneak-wrench flips spring return; position p closes the input channel p past its
  own, and the `D` tag reads the position; by hand it has `C`, `1`, `2` terminals), **Key
  Switch** (two positions, turned only with the new **Control Key** item), **Round Gauge** and
  **Linear Gauge** (a needle or bar over an analog output's value, wired like the number display;
  a wrench cycles the full scale 10, 100, 1000, 10000), **Hooter** (a warbling horn in one of four
  wrench-picked tones) and **Panel Clock** (the world's time). Each has an item, an icon and a
  recipe; computers see them in `getDevices()` by their ids.
  Needs testing: drag a speed dial on a door and on a station and watch a wired VFD follow; a
  quick click still steps by ten; scroll over a dial and a selector; a slider dragged up and
  down; a rotary switch set to 5 positions with the wrench, dragged through them, driving
  input channels 1 to 5 of a module; a spring-return rotary snapping back half a second after
  release; the key switch refusing a bare hand and turning with the Control Key; a gauge on an
  analog output at full scale 100 and 1000; the hooter's four tones; the clock's hands at dawn
  and noon; old cabinets and stations load with their devices unchanged.

## 0.129.0 — 2026-12-20

### Added
- **Remote breaker operation** (GitHub #12, item 6; roadmap phase 5a). A **Switchgear Section**
  with a breaker in the door, and the **Bus Duct Plug-In Breaker**, now have twelve hidden
  **Control** terminals in their splice editor, for 120 V control wiring: `C1`/`C2` a close coil
  (a pulse closes the breaker when its spring is charged; a held close does not pump), `O1`/`O2`
  a trip coil, a shunt trip by default or, with a wrench on the breaker face (a wrench click on
  the plug-in), an undervoltage release that holds the breaker open and opens it whenever it
  loses supply, `M1`/`M2` a 100 W spring charging motor that readies the spring in 2.5 seconds
  (the handle charges it too, and a remote close spends it), `13`/`14` and `21`/`22` auxiliary
  contacts that follow the breaker, and `S1`/`S2`, closed while the spring is charged. The
  breaker still trips on its own curve; a remote close from tripped resets it. Goggles add a
  line with the trip option, the spring and the coil volts.
- The Switchgear Section is a ComputerCraft peripheral and an OpenComputers component,
  `powergrid_switchgear`: `getInfo()`, `getState()`, `isClosed()`, `isTripped()`, `isLocked()`,
  `isCharged()`, `getCurrent()`, `getRating()`, `getLabel()`, `getLineupSize()`, `getTripMode()`,
  `close()` and `open()`.
  Needs testing: a cabinet relay output spliced to C1 and the neutral to C2 closes a charged
  section on a pulse and not again while held; the motor on M1/M2 charges the spring in about
  2.5 s (goggles say charging, then charged) and S1-S2 closes; shunt trip on O1/O2 opens it and
  blocks a close while held; wrench on the breaker face switches to undervoltage release and a
  dead O1/O2 then opens the breaker and refuses the handle; 13-14 into a cabinet input follows
  the breaker; pulling the breaker drops the control splices; the plug-in breaker does the same
  with a wrench click for the trip option; existing sections and plug-ins load with the spring
  discharged and the handle still works; `peripheral.find("powergrid_switchgear")` sees a section
  and `close()`/`open()` move it.

## 0.128.0 — 2026-12-20

### Added
- **Switchgear cell contactors have coils** (GitHub #12, item 1). Every contactor and
  combination starter in a Switchgear Cell now has control terminals in the cell's splice
  editor: `A1`/`A2`, a 120 V coil that pulls the unit in and holds between 84 and 132 V like a
  cabinet contactor's, `13`/`14`, an auxiliary contact that closes with it, and on a starter the
  overload relay's `95`/`96` (closed until it trips) and `97`/`98` (closed once it has). Run
  conduit from a controls cabinet to a cell knockout and splice an output or relay contact to
  A1 and the neutral to A2, and that one contactor is controlled on its own. A contactor whose
  coil terminals nothing is spliced to still follows the cell's redstone signal, so existing
  lineups behave as before. Goggles show "coil 118 V" or "redstone coil" per unit; computers get
  `coil`, `coilWired` and `coilVolts` in a slot's table.
  Needs testing: a cell with two contactors, one wired A1/A2 from a cabinet relay module and
  one not; the relay pulls only its contactor, redstone only the other; goggles read the coil
  volts; the auxiliary 13-14 spliced to a cabinet input reads the state; a starter's overload
  trip opens 95-96 and closes 97-98 and resets by hand; taking a contactor out drops its
  splices; a lineup saved before this update still switches on redstone.

## 0.127.1 — 2026-12-20

### Changed
- Built against the Power Grid AC fork **0.6.2-ac.17** (upstream 0.6.2 merged: triode, pentode
  and thyratron, through-board via, motor load floor). Still runs on stock Power Grid 0.6.2.
- `docs/PLANT_CONTROLS_ROADMAP.md`: the plan for the plant-engineering suggestions in
  GitHub #12 (cabinet-controlled switchgear, drag controls, more devices, desks, remote breaker
  actuation, HV switchgear, ship instruments, Create: Split the Atom).

### Fixed
- **The splice screen fits the window** (GitHub #11). A controls cabinet's splice panel, with
  four modules a rail and their terminals side by side, could be wider than the window, and the
  terminals along the sides sat off the screen. A panel wider than the window is now drawn
  smaller to fit it; nothing else about it changes.
  Needs testing: a cabinet with wide modules (a drive, a contactor) on every rail slot opens in
  fullscreen with both hub columns on screen, pins click where they are drawn, tooltips follow
  the mouse, scrolling still works; a small panel is unchanged.
- **Conduit held at a ship no longer freezes the client** (GitHub #10). With a run pending from
  a knockout on the world and the crosshair on a block of a Sable sublevel, the preview traced
  a path towards a point the main level holds as air, and the tracer flooded the whole
  neighbourhood every tick. The conduit and Cat6 previews now draw nothing between two
  different bodies, and flexible conduit, which never follows blocks, is never traced: its
  preview is the straight whip to the knockout under the crosshair, across bodies too, red when
  too long.
  Needs testing: flex pending from a world knockout, aim at an assembled ship: no freeze;
  aim at a knockout on the ship: a straight line; rigid conduit pending from the world and aimed
  at a ship shows nothing; previews on one body or on the world are as before.

## 0.127.0 — 2026-12-07

### Changed
- **The Cable Tray is a block that joins like a pipe.** The old tray, laid click by click as a
  run entity, is gone. A Cable Tray is now one block of ladder tray lying on whichever face you
  place it against, floor, wall or ceiling, and it joins the trays beside it on the same surface
  into one continuous ladder: a line is a straight run, two sides round a corner an elbow, three
  a T, four a cross, with an end rail across every side nothing joins. A tray item clicked on a
  tray's end copies its mount, so clicking along the end grows the run straight. Runs turn onto
  another surface at the block corner: a floor tray beside a wall joins a wall tray in the block
  above it and draws a riser up the wall to it, a ceiling tray the same down, and a wall tray
  hung off a floor tray's edge joins it through its back. Cat6 goes through as before: click the
  tray it enters, click the tray it leaves, and it is laid from tray centre to tray centre in one
  of ten lanes, following each surface and climbing at the corners. Breaking a tray drops its
  cables. Same recipe, eight blocks. Tray runs laid with the old item disappear from existing
  worlds when they load; the cables that ran through them stay where they are, and old tray items
  in inventories become the new block.
  Needs testing: trays on a floor join into a run with rails along both sides and closed ends;
  elbow, T and cross look right; trays on a wall and on a ceiling place and join; a floor run
  into a wall run shows a riser up the wall; a Cat6 from a jack through a floor run, up a wall
  and across a ceiling to another jack lays along the trays and lights up; a second cable takes
  the next lane beside it; breaking a tray in the run drops the cables; an empty hand reports
  lanes in use.

## 0.126.0 — 2026-12-06

### Added
- **Device call blocks from the Scan come with their arguments.** Clicking a method in the scan
  now drops a block with as many argument pins as the method's documentation lists, each pin
  named after its parameter (`setVoltage(volts:number)` gives one pin called `volts`;
  `setRange(min:number, max:number)` gives `min` and `max`). The names live in the block's
  text as `alias.method(volts)`, survive saving and the settings screen, and the call itself
  ignores them. Blocks from the palette are unchanged.
  Needs testing: clicking a drive's `setFrequency` in the scan leaves a block with one pin named
  after the parameter; opening its settings and pressing OK keeps the pin names; changing the
  method in the settings clears them; the call still works.

## 0.125.0 — 2026-12-06

### Added
- **PLC Scan lists the cabinet itself.** A "This cabinet" section opens the scan: the door with
  `D<cell>` for every device (kind and label), `E` and `P`; every module on the rail with the
  tags that reach it, live and marked writable (input, output, relay and analog channels, a VFD
  or drive module's `V<slot>.…`, a contactor's `K`, `.NC`, `.COIL`, `.OL`, `.95`, `.97`, `.A`,
  `.POLES`, `.RESET`, a relay's `CR`, a timer's `TR`, `.IN`, `.ELAPSED`, a voltage monitor's
  `VM`, `.V`, `.FAULT`); and the program memory written so far, every `C`, `N`, `T` and `S` name
  with its value. Click any of them for a Tag or Set tag block as in the other sections.
  Needs testing: a cabinet with an input module, a contactor and a voltage monitor lists all
  three with live values; pressing a door button flips its `D` tag; an HMI button on `N1`
  makes `N1` appear under Program memory; a search for `VM` finds the monitor.
- **Voltage monitor readings as tags.** `VM<slot>.V1`, `.V2`, `.V3` read each phase to N,
  `.V12`, `.V23`, `.V31` each pair line to line, and `.HZ` the line frequency (AC fork; 0 on
  stock Power Grid), all live for Tag blocks, HMI Values and Gauges, rungs and computers, next
  to the existing `.V` and `.FAULT`.
  Needs testing: a monitor on a 208Y/120 three-phase feed reads about 120 on `.V1`..`.V3`, 208
  on `.V12`..`.V31` and 60 on `.HZ`; an HMI Gauge on `VM1.HZ` follows a generator's speed.

## 0.124.0 — 2026-12-06

### Changed
- **PLC Scan: search and collapsed devices.** Every device in the scan is now one header line,
  closed until clicked, so a plant with many stations and devices reads as a list of names; click
  a name to show its tags or methods, click again to close it. A search box at the top narrows
  the list to the devices, tags and methods whose text contains what is typed and opens the
  matches, so typing `RS` shows every redstone port's tags and `getVoltage` every meter's method.
  Needs testing: devices start closed and open on click; typing in the box filters live and the
  list refresh every second keeps the open ones open; clicking a tag or method in a search result
  still drops the block.

## 0.123.0 — 2026-12-06

### Changed
- **Conduit Terminal Block is a device connector.** The four studs on its face are gone. It is now
  Power Grid's Device Connector for the end of a run: mount it on the device to feed, pull wire
  through the knockout, and the first two wires land on its line and neutral and feed the block
  behind. A Power Grid device that takes a connector (battery, heater, factory light, pump,
  electromagnet, contactor, winding, solar panel) is joined to line and neutral by hidden bus bars;
  a Forge Energy machine is fed through the connector's converter, with goggles showing the FE/t.
  Nothing hangs on the box any more. The recipe takes a Device Connector in place of the Wire
  Connector. A block placed in 0.119.0 keeps its conduit, but re-land its wires: only the first two
  points, line and neutral, exist now.
  Needs testing: mounted on a Power Grid heater or battery with a live run, the device runs and
  goggles say "Feeding the …"; mounted on an FE machine it charges and goggles show FE/t; mounted on
  stone goggles say nothing takes power; a hanging wire clicked on the box is refused; breaking the
  device behind leaves the box feeding nothing.

## 0.122.0 — 2026-12-06

### Added
- **PLC Scan of the controls network.** The scan now opens with what hangs on the controls
  jack, each with the PLC tags that reach it, read live and marked writable or write-only:
  stations with `B<station>.<cell>` for every door device (kind and label shown), redstone
  ports with `RS<n>` and `RI<n>`, the fire alarm panel with `FA`, `FA.TROUBLE`, `FA.SILENCED`,
  `FA.POWER`, `FA.DRILL`, `FA.SILENCE`, `FA.RESET`, `FA.Z<zone>` for every zone in use and
  `FA.<address>` for every device, drives with the VFD module that runs them and its `V<slot>.…`
  tags, and HMIs. Clicking a tag drops a Tag block set to it on the canvas; right-clicking a
  writable one drops a Set tag block. The OpenComputers devices follow in their own section.
  Needs testing: a station with a button labelled "Start" lists `B1.1 = 0` and reads 1 while
  held; a redstone port lists `RS1` writable and `RI1`; a panel with two zones lists both and
  its devices by address; a drive run by a VFD module lists `V1.RUN`, `V1.SPEED` and friends;
  right-clicking `RS1` leaves a Set tag block set to `RS1`.
- **Analog Output module terminals.** The module now has pins in the splice editor like the
  Analog Input module: channels 1 to 4 and COM. Each channel puts out the value the PLC wrote
  as a voltage against COM (within 24 V either way, 0 while the bus is dead), so a number can
  leave the cabinet as a voltage into another cabinet's Analog Input, an Analog I/O module or
  a meter.
  Needs testing: the module shows 1-4 and C in the splices; channel 1 wired to an Analog Input
  channel in a second cabinet with `AO1.1` set to 7 reads about 7 on `AI1.1` there; a
  voltmeter across 1 and COM reads the value.

## 0.121.0 — 2026-12-06

### Added
- **PLC Scan.** A Scan button on the PLC screen lists every device on the cabinet's internal
  network like an OpenComputers analyzer: alias (the label when there is one), type, position,
  and every method with its signature and documentation. Read methods (`get…`, `is…`, `has…`,
  `read…`, `can…` with no arguments) are called live and show their value, refreshed every
  second while the screen is open; nothing else is called. Hover a method for its documentation,
  click one to drop a Device call block already set to it onto the canvas. The device list the
  PLC keeps now carries each method's documentation and the device's position.
  Needs testing: a voltmeter and a drive on a cabinet's internal Cat6 show in the scan with
  live values that follow the circuit; clicking `getVoltage` leaves a Device call block set to
  `alias.getVoltage`; the list scrolls with many devices; the screen opens with no OpenComputers
  devices and says so.

## 0.120.0 — 2026-12-06

### Added
- **Device labels.** A name tag or the label maker on any block with a network jack labels it:
  line voltmeters and ammeters, VFDs and drives, radios, rangefinders, stations, redstone ports,
  transformers, CT cabinets, fire alarm panels, HMIs, helms, rail feeds and collectors, chain
  anchors, wall jacks. Goggles show the label under the title, and on a controls cabinet's
  internal network the label is the alias the PLC knows the device by, so a voltmeter labelled
  "Main V" is `Main_V` in the Device call picker, in Lua and in Rungs instead of `voltmeter1`.
  Non-name characters become underscores and a repeated label gets `_2`, `_3`. A plain tag clears
  the label. The controls cabinet keeps its own door nameplate.
  Needs testing: tag a voltmeter on a cabinet's internal Cat6 and see the label in the PLC's
  Device call picker and in `devices()`; goggles on the meter show it; the label survives a
  reload; a plain tag clears it; a tag on the cabinet door still labels the door.

## 0.119.0 — 2026-12-06

### Added
- **Conduit Terminal Block**: Power Grid's Wire Connector for the end of a conduit run. The
  Conduit Socket's 6 x 6 x 3 fitting with a knockout on one edge and four studs, L1, L2, L3 and
  N, on its face. The first four wires pulled through the run land on the studs by themselves,
  ordinary Power Grid wire lands on the studs from the room, and an empty hand opens the splice
  editor to move the landings. Mounts on any face and turns four ways with the wrench, like the
  socket and the RF connector. Crafted from a Power Grid Wire Connector between two iron nuggets
  with a nugget below.
  Needs testing: a run into the knockout with four wires pulled lands them on L1, L2, L3, N and
  hanging wire from a stud reaches a lamp or a panel lug; the studs are clickable on every
  mounting face and turn; the item model and the recipe show in JEI.

## 0.118.6 — 2026-12-06

### Changed
- The Controls Cabinet's two network jacks are labelled. Aimed at with a cable, the left one
  reads "PC Connection" (the cabinet's own network, where computers see it) and the right one
  "Controls Connection" (the PLC's external port) instead of both saying "Network Jack", and the
  cabinet carries the lettering PC and CONTROLS on its sides just above each jack.
  Needs testing: the lettering sits on the side faces between the jack and the knockout above it
  on all four facings, reads the right way round, and is on the matching side of the hover name.

## 0.118.5 — 2026-12-06

### Fixed
- Conduit aboard a Sable ship could not be clicked at all in 0.118.4 (GitHub #10): no wire
  pulled, no cutters, no bender. The game's own ray never picks a Power Grid block wire; Power
  Grid's pick does, and for a run standing in the world it casts in the world's coordinates from
  the entity's box and wants the point back in them. 0.118.4 answered that pick in the ship's
  frame, which it never asks in, so no run aboard was ever hit. It is answered in the world
  again, with the legs met in the ship's frame and the point brought back out, so a run on a
  turned ship is clicked where it is seen.
- The splice editor no longer outgrows the window. With enough runs landed on a cabinet or a
  panel, the hub columns made the panel taller than the screen and it ran off the top and the
  bottom; aboard a ship this first showed in 0.118.3, when the editor began finding the runs
  there. The panel now stops at the window's edge and the gutters, hub columns and centre scroll
  between the title and the hint, with a scrollbar at the right. The editor also waits a second
  for its box to reach the client before closing, instead of closing at once when the box lags
  the click aboard.
  Needs testing aboard an assembled ship, turned since assembly if possible: wire pulled through
  a run laid aboard, cutters and the bender on it, a run continued from its end; a cabinet or
  panel with enough runs landed that the editor scrolls, and the "List view" link and the hint
  staying put while it does; whether a panel aboard still takes several clicks to open its
  editor, and what each click that fails does instead.

## 0.118.4 — 2026-12-03

### Fixed
- Conduit routed aboard a Sable ship, second pass at GitHub #10. A run on a ship stands at the
  world position the ship holds it at but keeps its legs in the ship's own frame, and the open
  end of such a run was located as its world position plus its legs, which is right only while
  the ship still lies exactly as its plot does. Once the ship had tilted or turned, every click
  that went on from a run's end (a route laid wall by wall, a run finished on a knockout, two
  runs joined, a run picked up at its end) started from a point off the wall or inside it, so
  the tracer found no path or laid the next piece from the wrong place, and the preview showed
  the same. Ends are now found in the ship's frame, from where the run was laid there.
  - Flipping or sliding a run with the bender keeps its place on the ship; it was set down at
    the wrong spot, or put back by the next tick.
  - A conductor pulled through a run aboard was routed from its landing to the run's world
    position, a path across the whole map, so its hit box spanned the map and every entity
    lookup in the level had it to consider. It is routed in the ship's frame now.
  - A run's hit box aboard is the hull of its legs as the ship holds them, so a run on a turned
    ship is clicked where it is seen and found by the lookups around a knockout; Power Grid's
    own pick, which casts in the ship's frame, is answered in that frame.
  - A run aboard takes its light, and a concealed run its exposed stretches, from the ship's
    own blocks rather than from whatever lies in the world beneath it.
  - The bender's leg picking, grabbing, sliding, diagonals and cuts work in the ship's frame,
    where the clicks on the ship's blocks already are; a cut keeps both halves on the ship. Its
    outlines are still drawn as axis-aligned boxes, which fit only while the ship lies as its
    plot does.
  - A carried run no longer rebakes its leg boxes every tick on a moving ship.
  Needs testing on a ship that has moved since assembly (sailed, tilted, turned): a run from a
  knockout along two walls to another knockout, click by click, with the preview watched; two
  open runs joined end to end; a run grabbed, slid, cut and flipped with the bender; wire
  pulled through a run laid aboard, and the splice editor of both boxes.

## 0.118.3 — 2026-12-01

### Fixed
- Breaker panels and conduit fittings on Sable ships, first pass at GitHub #10:
  - The breaker spaces outlined while a breaker is in hand were drawn at the ship's far-off plot
    coordinates, so no outline showed on a panel aboard; they are now drawn where the ship holds
    the panel and turned with it, as the conduit preview is.
  - A fitting, panel or gang box looking for the run on one of its knockouts, or the cord on one
    of its receptacles, searched around its own plot position, where no run or cord ever stands:
    on a ship the entities stand where the ship holds the block. The search now goes there. On
    the client that lookup is the only one there is, so the splice editor showed no pulled
    conductors for runs on a ship, boxes drew their knockouts as empty (the "ends" of a run
    looking wrong), and goggles listed no runs.
  Still open from the report, pending the reporter's log: breakers and rail modules that do not
  appear after being placed aboard, and the slowdown. Placing a module with no slot under the
  cursor already falls back to the first free slot, so the click geometry is not what fails
  there; the server's result is not reaching the client, or the click is not reaching the server.
  Needs testing on a ship: a breaker held at a panel aboard should outline its spaces; a run
  landed on a box aboard with wire pulled through should show its conductors in the box's splice
  editor and its knockout drawn as used.

## 0.118.2 — 2026-12-01

### Changed
- In the splice editor, hovering or picking a pin lights what is spliced straight to it in
  yellow and what is reached through further splices in orange, wires and pins alike, so a
  chain of landings reads at a glance.

## 0.118.1 — 2026-12-01

### Fixed
- Crash on loading any controls cabinet in 0.118.0: the circuit's first build, which Power Grid
  runs from the superclass constructor before the block entity's fields exist, reset the speed
  dials' table and found no table.

## 0.118.0 — 2026-12-01

### Changed
- Door devices are wired by hand, all of them but the number display: there is no channel
  wiring to choose any more. A button for the PLC goes from the supply's `+` through its contact
  into an input module's channel, a light on an output from the output channel to the supply's
  `-`, a start button straight into a coil or a drive's `DI1`. The **speed dial** is a 10 kΩ
  potentiometer with `+`, `W` and `-`. Devices on cabinets saved before this come off their
  channels and have to be spliced.
- The **Drive Module** has control pins on its second slot and the **VFD Control Module** the
  same seven on its own: `+24`, `DI1` start, `DI2` stop, `DI3` reverse above; `+10`, `AI` speed
  (0 to 10 V) and `COM` below. A drive's `+24` and `+10` are made from its own line input; the
  VFD module's come from the cabinet bus. Each has a **control mode**: *terminals*, or *PLC /
  Modbus*, where the pins are ignored and `V<slot>.start`, `.stop`, `.reverse`, `.speed` from the
  PLC or a computer run it; `V<slot>.mode` reads it. Needs testing: a start/stop station and a
  dial on a drive's pins on the fork, the same through the PLC in Modbus mode, a dial into an
  analog input module read as volts by the PLC, and a world saved with 0.117 cabinets.

## 0.117.1 — 2026-11-30

### Added
- A button's lamp can be wired by hand: set a momentary, up, down or toggle button's backlight to
  *wired by hand* (the last choice past the output channels) and its cell gains `X1` and `X2` in
  the cabinet view; the cap lights at 5 V or more across them, as do pilot lights and buzzers
  wired by hand now. Numbered after every other terminal, so nothing spliced so far moves. Needs
  testing: a start button's lamp across the contactor's T1 and neutral.

## 0.117.0 — 2026-11-30

### Changed
- The controls cabinet is wired like a panel, pin for pin. The cabinet's own Line and Neutral
  are gone: the **power supply module** has `L` and `N` on top and its regulated DC bus, 12, 24
  or 48 V as set in its settings, on `+` and `-` underneath; the I/O modules run on that bus,
  input modules read against a `COM` of their own, and the **PLC** has `+` and `-` that must be
  fed or it does not run. Every **coil** (contactor, control relay, timer relay) has `A1` and
  `A2` and pulls in only on the volts across them, within 70 to 110 % of its rating; a contactor
  also has a `13`-`14` auxiliary contact. A rung is now a contact in series with that wiring, and
  a coil without one follows its terminals. The **voltage monitor** has an `N` terminal, reads
  each phase to N or phase to phase as set, and trips on whichever of under voltage, over voltage
  and a lost phase are ticked. **Door devices** can be *wired by hand* (the last choice past the
  module channels): the device then has terminals on its own cell in the cabinet view, `1`-`2` of
  a button or toggle, an E-stop's contact that opens when pressed, `C`, `L`, `R` of a selector,
  `A1`-`A2` of a pilot light or buzzer that comes on at 5 V, and splices into any circuit.
  Older splices keep their numbers; a cabinet's old Line and Neutral splices are simply unused
  and the supply must be spliced to the PSU's `L` and `N`.
- A pin reference for every module and device, `docs/CONTROLS_CABINET_PINOUT.md`.
  Needs testing: a start/stop station wired by hand through a contactor coil with the seal-in on
  13-14 and no rung at all; a pilot light across the contactor's T1 and N; the PSU at 12, 24 and
  48 V feeding a PLC and a 24 V relay coil; a monitor reading phase to phase.

## 0.116.0 — 2026-11-30

### Added
- **Drive Module**: a drive on the controls cabinet's rail, two slots wide, with the lines in on
  its first slot's top terminals and the motor out on the bottom ones. On the powergrid-ac fork it
  is the Three-Phase Drive's inverter (`L1`, `L2`, `L3` in, `U`, `V`, `W` out, rated volts per
  hertz, hertz range); on stock Power Grid it is the Digital Voltage Regulator's converter (`L+`,
  `L-` in, `M+`, `M-` out, volts range, 20 A limit). It is run like the VFD Control Module, from
  Start, Stop, Reverse and a Speed Dial, with a ramp per second, and the PLC and computers read
  `V<slot>.run`, `.hz`, `.out`, `.amps` and `.in`. Needs testing: on the fork, a motor on U, V, W
  through a start/stop station and the dial; on stock, a DC load on M+, M-; the ramp; reverse; the
  cabinet view's two-slot box and its terminal pins.

## 0.115.0 — 2026-11-30

### Changed
- The controls cabinet is an open enclosure with two DIN rails of four slots each, eight a section
  (an extension's rails are slots 9 to 16), and its door is now an item, the **Controls Cabinet
  Door**, hung on the front like a breaker panel's cover. With no door, or the door swung open
  (sneak-right-click with an empty hand), the rails and the modules on them are in view, drawn
  with their colour bands and a light for each relay device's contacts; a module goes onto the
  slot you click, a contactor pole or overload relay onto the contactor you click, and wire
  cutters take off the module under them (sneaking with them takes the open door off, once its
  cells are empty). The door's devices swing out with it and can be worked only while it is shut.
  Cabinets saved before this release read as having a door and keep their modules and devices,
  moved to the same places on the wider rails, but their splices were numbered against the old
  terminal table and are dropped: open the cabinet and splice it again. The cabinet view draws
  the two rails a section with a wireway between them.
  Needs testing: place modules by clicking slots with the door open, swing the door with devices
  on it, take the door off and hang it again, and reopen a world saved with 0.114 cabinets.

## 0.114.0 — 2026-11-30

### Changed
- The controls cabinet has one screen. An empty hand on the door (or sneaking) opens the cabinet
  drawn as it is built: the DIN rail with the modules side by side, each with its terminals
  along its top and bottom edges numbered as on the device (`L1`..`L4` over and `T1`..`T4`
  under a contactor, `13`/`14` and the rest on a relay, `1` to `8` on an I/O module, the
  supply's `L` and `N` at the left end), a wireway between one rail and the next, the knockouts
  either side and the door's cells underneath, lit by what they are doing. Click a module or a
  cell to open its settings; a **List view** link shows the old full list. Wires from rail
  terminals run straight up or down into the nearest raceway and along it to the ducts, so a
  cabinet's wiring reads like a panel. Needs testing: splice a run onto a contactor's poles and
  onto an I/O module's channels across two rails and check the wires draw cleanly; open each
  module's and cell's settings from the view and come back.

## 0.113.0 — 2026-11-30

### Added
- Relay-panel devices for the controls cabinet, so basic controls run with no PLC and no
  computer. Each sits on the DIN rail like a module and has a coil closed by one rung of ladder
  text typed in the cabinet's screen, in the PLC's names plus the devices' own (`K3`, `K3.13`,
  `K3.21`, `K3.OL`, `K3.A`, `CR2.NC`, `TR1`, `VM4`):
  - **Contactor**: one power pole on its slot's I/O terminals (`K3 L1` in, `K3 T1` out in the
    splice editor), up to four with **Contactor Pole** items right-clicked onto the cabinet; the
    poles are real switched wires carrying the motor's current. Its coil is wound for the 24 V
    bus, 120 V or 208/240 V, chosen in the screen: a line coil holds only while Line is within
    70 to 110 % of its rating, and a cabinet of line coils needs no power supply module.
  - **Overload Relay**: clips under a contactor, trips it on the hottest pole's current on a
    class 10 curve (ten seconds at six times full-load amps, about a minute at twice, a quarter
    of an hour at 1.2 times, never at or under 1.05), reads `K3.OL`, `K3.95` and `K3.97`, and
    resets from the screen once cooled or by writing `K3.RESET`.
  - **Control Relay**: two NO and two NC dry contacts on its terminals (13-14, 23-24, 31-32,
    41-42).
  - **Timer Relay**: on delay, off delay, interval or flasher on its rung, a tenth of a second to
    a quarter of an hour, with a NO and an NC contact.
  - **Voltage Monitor**: closes its contact while the cabinet's Line, or the three phases on its
    sense terminals, sit inside its under and over window around 120, 208, 240, 277 or 480 V
    for its delay, and, with the AC fork, rise in the order it is set to want.
  A pressed E-stop drops every coil. Rungs scan every tick in slot order and the PLC and
  computers can read each device by its tag or drive its coil (`readTag`/`writeTag` on the
  peripheral, `readTag`/`writeTag` on the OpenComputers component). Needs testing: a start/stop
  station on a contactor feeding a motor (`(D1 | K1.13) & !D2`), an overload tripping a stalled
  motor and resetting, a timer in each mode, a voltage monitor on a dropping supply, and that
  the coils and contacts survive a world reload.

## 0.112.10 — 2026-11-30

### Fixed
- Three recipe load errors with Create: Power Plant Grid 0.1.4 installed: the recipes this mod
  supplies for its synchroscope, alternator clutch and alternator terminals named items that
  the 0.1.4 release edition declares but never registers, so every world load logged a parsing
  error for each. The recipes and their advancements now also require the item to exist, so
  they stay out until a Power Plant Grid build registers it. Needs testing: no
  `powergrid_modernized:ppg/...` errors in the log on world load.

## 0.112.9 — 2026-11-30

### Changed
- Built against powergrid-ac 0.6.2-ac.1, the fork's merge of stock Power Grid 0.6.2 (released
  2026-11-15). Nothing in the mod changed for it: the sources compile and the tests pass against
  the new jar unaltered, and the one jar still loads on stock 0.6.2. The version bump matters to
  other addons: Create Aeronautics: Gadgets & Gizmos 2.0.0 only accepts Power Grid 0.6.2 and up,
  so a pack with it needs the 0.6.2 fork jar (or stock 0.6.2) rather than 0.6.1-ac.16.
  Needs testing: a world saved under 0.6.1-ac.16 opened under 0.6.2-ac.1, with the AC blocks,
  meters and the controls cabinet checked.

## 0.112.8 — 2026-11-29

### Fixed
- Flexible conduit on Sable ships (GitHub #9, follow-up):
  - A flex between two knockouts, and a whip from a run's end, now survive a ship being made or
    taken apart. A whip only remembers the knockout it hangs to, which no hook ever moved, so it
    hung to empty air where the block used to be; the hook now moves that memory with the block.
    A flex, or a run whose whip reaches another body, has its two ends moved each on their own, so
    one from a ship to the ground keeps following the ship.
  - A whip can now be hung from the end of a rigid run to a knockout on a ship, or from a run on a
    ship down to the ground; it was refused as reaching between bodies. The run closes on that
    knockout as before, and the wire pulled through run and whip is routed in the run's own
    coordinates, so a knockout on another body no longer sends it across the world.
  Needs testing: a flex between two knockouts on a ship, one from a ship to the ground, a whip from
  a ground run to a ship box and from a ship run to a ground box, each through assembly, sailing
  and disassembly, with wire pulled through and the load checked.

## 0.112.7 — 2026-11-29

### Fixed
- Cat6 cables, hanging and routed through blocks alike, now survive a ship being made or taken
  apart (GitHub #9, follow-up). Their ends sit on network jacks, which Power Grid's electrical
  behaviours never list, so neither Power Grid's assembler hook nor the mod's found them, and the
  old jack took them down. The hook now asks every cable in the level whether its jacks move: a
  routed cable whose two jacks both move is carried like a conduit run; a hanging cable has each
  end moved on its own and hangs itself anew, so one strung from a ship to the ground keeps
  following the ship as Power Grid's own wires do. A cable whose ends were just moved ignores the
  old jack going away. Needs testing: a hanging cable between two jacks on a ship, one from the
  ship to the ground, and a routed cable between two jacks on the ship, through assembly,
  sailing and disassembly, with the network traffic checked on each.

## 0.112.6 — 2026-11-29

### Fixed
- Wire pulled through conduit now survives a ship being taken apart (GitHub #9, follow-up).
  Create Aeronautics teleports every entity out of the ship's plot before the blocks move, and
  Power Grid treats that teleport as the wire's chunk unloading: the conductor's electrical wire is
  set aside, so Power Grid's own assembler hook no longer sees the conductor, never moves its ends,
  and the old box takes it down. The mod's hook now moves any conductor whose ends still sit on the
  run's old boxes, wherever the conductor itself now stands, and a conductor refuses a second move
  or turn in the same tick, so it is handled exactly once whichever hook reaches it first. Needs
  testing: assemble with wire pulled through conduit, sail, disassemble; the wire should still be
  in the conduit and the lights it feeds should work.

## 0.112.5 — 2026-11-29

### Fixed
- Conduit now survives a ship being taken apart, not only being made (GitHub #9, follow-up).
  Create Aeronautics disassembles a ship by moving every entity in the ship's plot into the world
  itself before it asks Sable to move the blocks; the mod's assembler hook then moved the runs a
  second time and threw them far away. The hook now moves a run or conductor only when it still
  stands at one of its old ends, which is the case on assembly and never on Aeronautics'
  disassembly. Needs testing: assemble with conduit and wire aboard, sail, disassemble, and
  check the runs, the wire and the lights at every step.

## 0.112.4 — 2026-11-29

### Fixed
- Conduit that existed before a ship was assembled stayed behind in the world while its boxes
  sailed off (GitHub #9, follow-up). Sable moves only hanging entities with the blocks; its
  retain-in-sub-level tag, which the mod relied on, only keeps an entity from being kicked out of
  a ship's chunks. The assembler hook now sets the run, and the conductors pulled through it, down
  at the new place itself, on assembly and on disassembly, and a conductor remembers where its run
  now stands so it is not mistaken for lost when the old chunk unloads. A run taken off a ship is
  also un-stuck from it. Needs testing: lay a run with wire between two boxes, assemble, sail,
  disassemble; the run and wire should go along both ways and the lights should keep working.

## 0.112.3 — 2026-11-29

### Fixed
- Assembling or disassembling a Sable ship with conduit aboard threw a concurrent modification
  error from the mod's assembler hook, which cut Sable's assembly short: the ship came apart, and
  the wire in the conduit was left stranded (GitHub #9, follow-up to 0.112.2). The hook now
  gathers the runs to carry before it moves any of them, since moving one re-registers it with
  its boxes. Needs testing: the same assemble, sail, disassemble round with wire pulled through
  the conduit.

## 0.112.2 — 2026-11-29

### Fixed
- Conduit on Sable ships, second pass (GitHub #9). Runs did not survive assembling or
  disassembling a ship, and placing on a ship showed no preview.
  - Power Grid carries only wires that carry current when a ship is made or taken apart; a
    conduit run, a Cat6 route or a tray run carries none itself, so its ends were left behind and
    the run came down with the old blocks. The mod now moves those runs' ends and turns their legs
    with the blocks at the same moment, and a run whose ends were just moved is no longer taken
    down by the old block going away. A run with one end off the ship still comes down.
  - The placement preview on a ship is drawn where the ship holds that spot and turned with it,
    for direct, concealed and traced runs alike; it was drawn at the ship's far-off plot
    coordinates, out of sight.
  Needs testing: lay runs with pulled conductors across a ship's deck, assemble, sail, disassemble;
  check the runs, their wires and the lights they feed; place a run while aboard and watch the
  preview.

## 0.112.1 — 2026-11-29

### Fixed
- Conduit, pulled conductors, Cat6 routes and tray runs on Sable ships (GitHub #9, first pass):
  - A run laid on a ship is adopted by the ship the moment it is made, instead of up to a second
    later, and the clients are told, so it draws turned with the ship from the first frame.
  - The mod's run entities are in Sable's retain-in-sub-level tag, as Power Grid's block wire is,
    so assembling a ship carries them aboard and disassembling it sets them down, while Power
    Grid moves their endpoints; the run then finds its ship again from where Sable put it.
  - A run flipped or cut with the bender keeps its ship; nipples the boxes lay, and routes laid
    through a tray, are stuck to the ship like a player's runs.
  Needs testing on a ship: lay a run across its deck, assemble and disassemble, cut a run, and
  land conduit on a box aboard; report what still floats.

## 0.112.0 — 2026-11-29

### Added
- 2-Pole and 3-Pole GFCI Breakers, 1-50 A: the one load neutral point sits on the head space and
  the breaker sums what goes out on every pole against what comes back, so a 240 V load with a
  neutral or a three-phase one is protected as a whole. Made like the single-pole one from the
  2-pole and 3-pole breakers (GitHub #6).
- The guide's Controls Cabinet and HMI sections open with a numbered first-cabinet and
  first-screen walkthrough and a list of the usual reasons nothing happens (GitHub #4, #8).

## 0.111.4 — 2026-11-29

### Fixed
- In the breaker panel's splice editor a GFCI breaker's neutral pin crowded its rating off the
  space: the rating was squeezed into what was left beside two pins and cut short. With any GFCI
  fitted both columns are now a pin wider, so every rating has the room it has in a plain panel
  (GitHub #5).

## 0.111.3 — 2026-11-28

### Changed
- NEMA cords lie straighter on the floor: about half the sideways swing, in longer, lazier curves.

## 0.111.2 — 2026-11-28

### Fixed
- Opening the splice editor on an empty gang of a box crashed the game since 0.111.0 (the
  receptacle check asked a missing device).
- A NEMA cord clicked on the ground laid its cord end but never ran the cord to it: the item
  handed the second click back to Power Grid, which re-aimed at the ground and missed the little
  end. The item now connects the pending plug to the end itself, by length, taking the cord from
  the stack.

## 0.111.1 — 2026-11-28

### Changed
- The rotary switches' small forms are four pole like the enclosures. The conduit box covers carry
  eight screws (isolator) or twelve (changeover) round a smaller plate, lines and source 1 down the
  viewer's left, loads and source 2 down the right, the changeover's loads along the bottom. The
  gang devices are two gangs wide (isolator) and three (changeover), their points running on into
  the gangs they cover; a wide device's points now reach past its own gang in the splice editor.
  Any of these placed under 0.110.1 should be taken out and put back.

## 0.111.0 — 2026-11-28

### Added
- NEMA receptacles as gang devices: 5-20R, 6-20R, 14-20R and 14-50R, the 14s with three poles.
  Each takes only a cord of its own plug; Power Grid's copper cord is a 5-15 and fits the duplex
  and the 5-20R.
- NEMA cords, 5-20, 6-20, 14-20 and 14-50: Power Grid cords with a third pole for the 14s. On a
  floor they lie across it, snaking as a cord does when it is thrown down, with a hit box that
  follows; in the air they hang.
- Extension cords: a NEMA cord clicked on the ground lays a Cord End, its receptacle on the
  floor, and runs to it; the next cord of the same plug carries on from it.

## 0.110.1 — 2026-11-28

### Added
- The rotary switches in their smaller forms. Conduit box covers: a Rotary Isolator Cover (single
  pole, Line to Load, OFF/ON) and a Rotary Changeover Cover (single pole, 1 - OFF - 2, Common from
  Source 1 or Source 2, a third screw under the plate); a bare hand on the knob turns it, the rest
  of the plate opens the editor. Gang devices: a Rotary Isolator (two poles, Line and Load twice)
  and a Rotary Changeover (one pole, Common, Source 1, Source 2); a click turns the knob a position.
  Both forms show their position in goggles. Blank cover or iron nugget with a copper nugget and
  red dye, the changeovers with a second copper nugget.

## 0.110.0 — 2026-11-28

### Added
- Rotary isolation switches, four pole (L1, L2, L3, N): the Rotary Isolator, two positions, OFF
  and ON, line lugs on the top edge and load lugs on the bottom; and the Rotary Changeover
  Switch, three positions, 1 - OFF - 2, source 1 on top, source 2 up the side, the load on the
  bottom, never both sources at once. Knockouts top and bottom (and on the changeover's side)
  for conduit up to 2", the splice editor on a shift-click, hanging wire on the lugs, a breaker
  lockout at OFF. Iron plates round red dye over copper, the changeover with a row of copper.

## 0.109.1 — 2026-11-28

### Added
- Flexible conduit in 1/2" and 3/4" as well as 1", each from a conduit of its size between two
  string. A whip on a run's end must be the run's size.

### Changed
- The whip on the end of a rigid run is its own entity again, hung from the run's open end to the
  knockout. The rigid run is not extended or altered: its legs stay as laid, its outline and the
  bender see only them, and it is closed on the knockout through the whip so wire pulls through
  both as one. Cutters or wire on the whip work the run; the whip goes when the run does.

## 0.109.0 — 2026-11-28

### Added
- Recessed Can Light and Recessed Puck Light: blocks of their own, set into a ceiling, soffit or
  wall block, which goes on looking like itself with the trim ring and glowing lens flush in its
  face. Lamp, L and N and three knockouts are inside the block, reached by concealed runs; a
  click on the trim stands for the nearest knockout, as on a gang box in a wall. Lit, it throws
  its glow on the floor like any fixture. Crafted from an iron plate (can) or nugget (puck), a
  glass pane, a copper nugget and redstone, two at a time.
- A flexible whip on the end of a rigid 1" run: flex on the run's open end and then a knockout
  (either order) hangs a sagging whip from the run to the knockout and closes the run, so wire
  pulls through both as one. The bender works only the rigid legs. Breaking the run gives the
  flex back.

## 0.108.2 — 2026-11-28

### Added
- Two fixture designer presets: **Can**, a slim white downlight with a glowing lens in a trim
  ring that hides the canopy plate, and **Puck**, a small disc light on the plate painted white.
  Both keep their lamp inside, pointing into the ceiling, so only the lens shows.

## 0.108.1 — 2026-11-27

### Added
- Concealed runs can be routed by hand: with a run pending from a knockout, clicking a solid
  wall block lays the run into it, turning at the block's centre, and leaves it open there for
  the next block or the knockout that finishes it. Each leg is still routed for solid cover
  between the points chosen. From an inset box or a run under way a plain click does; from any
  other knockout, sneak. The preview shows each leg.

### Fixed
- A fixture hung from a 1-gang box set into the ceiling was never wired when the box's two
  knockouts both carried runs, in and on to the next fixture: the box looked for a free knockout
  and found none. Every gang box now has a fixture knockout of its own behind the plate, used
  only for that nipple, so the real knockouts are the player's.

## 0.108.0 — 2026-11-27

### Added
- The fire alarm panel is a computer device over its Cat6 jack: ComputerCraft peripheral and
  OpenComputers component `powergrid_fire_alarm`, with the panel's state, every device with its
  status and zone, every zone, Silence, Reset and Drill, and the events `fire_alarm` and
  `fire_device` as they change. The PLC's FA tags are unchanged and work alongside. The guide
  documents both, the FA tags for the first time.

## 0.107.2 — 2026-11-27

### Fixed
- The monitor module never saw its contact close: its sense circuit was a floating island of
  its own beside the loop in the box's network, and the solver leaves a network with two such
  islands at zero everywhere, so a jumper across Contact A and B read no current (and N.C. mode
  tripped at once, reading it open). The sense circuit is now referenced to Loop - through a
  megohm, which draws nothing and lets it solve. A unit test covers the module's circuit.
- The user guide gains a monitor module paragraph.

## 0.107.1 — 2026-11-27

### Added
- Smoke detectors, covers and gang devices alike, sense Advanced Chimneys' smoke when that mod
  is installed: an outlet pouring smoke below the detector, within six blocks sideways and
  sixteen down with a clear rise to the detector's height, trips it, so a fire or an unvented
  furnace on the floor of a tall room reaches the detector on its ceiling. Read by reflection;
  nothing changes without the mod.

### Fixed
- Wire on a gang box set into a wall said "Only conduit fits a hub": on an inset box every
  plate click resolves to a knockout, and the knockout check ran before the wire pull. The pull
  now comes first, into the run on the knockout nearest the click.

## 0.107.0 — 2026-11-27

### Added
- Smoke Detector and Heat Detector gang devices: the detector covers' equals for a gang box, on
  the initiating loop like a pull station, sensing the same way (four blocks and anything burning
  for smoke, the next block over for heat, ten seconds' hold).
- The fixture designer's canopy plate takes a colour: a Canopy field beside the box grid, and a
  right-click on a swatch. The placed fixture's plate is tinted with it.
- The wire label window in the splice editor shows the twelve wire colours under the label field,
  to pick one outright instead of cycling.
- The fire alarm horn has its own sound: one temporal-three cycle, three pulses and a pause,
  played once a cycle by horn strobe covers and gang devices in place of the note-block beeps.
- A Drill key on the fire alarm panel's screen sounds the alarm with no device in alarm; Reset
  ends it. Until now only a PLC could start a drill.

### Changed
- The annunciator is an operator's station: its screen shows the panel's state, devices and
  zones but offers only Drill, Silence and Reset. Zone assignment, zone names and Remove are at
  the panel alone, and the server refuses them from an annunciator.

### Fixed
- Lights stayed on after the switch box feeding them was broken, concealed runs or not: a device
  only read its wire while Power Grid called it converged, which a wire whose network is gone
  never is again, so it kept the last reading. Every device that reads a wire now treats one with
  no network behind it, or one that does not settle, as dead and reads zero: custom fixtures,
  strip lights, the conduit box lamp and horn, the gang box horn strobes, the fire alarm panel's
  feed, air handlers and condensers (and so thermostats' calls), the line ammeter, radios.
- A gang box set into a wall came out upside down: the sneak that asked for the inset was also
  read as Power Grid's half-turn-on-sneak placement. The inset box is now placed the way a box
  on the wall would be.

## 0.106.2 — 2026-11-27

### Added
- With the wall view on, a gang box set into a wall shows its knockouts through the wall, pale
  where free and blue where a run lands, so a plate click can be aimed at the right one.

## 0.106.1 — 2026-11-27

### Fixed
- Wire on a box set into a wall always went into the first knockout's run, so with two runs on
  the box the second could never be pulled. The click on the plate now chooses, as when laying:
  upper half for the knockout above, lower for the one below. Cutters choose the same way.

## 0.106.0 — 2026-11-27

### Added
- A gang box set into a ceiling, wall or floor is a fixture box: a custom fixture hung from it is
  wired to it on its own, with a nipple from a free knockout to the fixture's mount knockout, a
  black and a white 14 AWG lead pulled through, and the leads spliced to L and N at the fixture.
  The circuit is finished in the box's splice editor. The leads go with the fixture.

## 0.105.0 — 2026-11-27

### Added
- A key, H by default, turns the goggles' view of wiring inside the walls off and on.
- Gang boxes have a knockout above and one below every gang: two on a 1-gang as before, four on
  a 2-gang, six on a 3-gang (plus its two side ones), eight on a 4-gang. Knockouts are numbered
  top row first, then bottom, then sides, so runs landed on a 2-, 3- or 4-gang box before this
  release may show at a different knockout; land them again if it matters.
- Where a concealed run crosses open air, out of the wall into a panel or a hung box, or across
  a doorway, that stretch draws as plain conduit for everyone; only what lies inside blocks is
  hidden.

### Fixed
- A concealed run with both ends in the wall could not be taken out: sneaking with cutters never
  reached the box, since the game skips a block's click handling for a sneaking player holding
  an item. Cutters now work a concealed run from any fitting it ends on, through the click event:
  the last wire out, then the empty run; sneaking takes the run out at once.

## 0.104.1 — 2026-11-27

### Fixed
- A gang box set into a wall could not start or take a conduit run: its knockouts are inside the
  block, with nothing to click. Conduit clicked anywhere on its plate now takes the free knockout
  nearest the click (upper half of the plate for the one above, lower for the one below, the ends
  for a 3-gang's side ones), and the aiming preview shows the same choice.

## 0.104.0 — 2026-11-27

### Added
- Concealed conduit runs: bend from a knockout on a gang box set into a wall, or sneak on the
  finishing click, and the run goes straight through the blocks between the two knockouts, in the
  axis order that keeps the most of it inside solid blocks, with nothing on any surface. The
  bender leaves it alone; its box stands in for it: wire on an inset box pulls into the run, wire
  cutters on the box pull the last wire out, and sneaking with cutters takes the run out.
- The placement preview draws a concealed run's legs through the wall, and goggles show laid
  ones the way they show chaseway sleeves.

### Changed
- Chaseways are for exposed conduit crossing a wall, floor or ceiling; the guide says so, with
  chases and in-wall boxes kept as the alternative they are.

## 0.103.0 — 2026-11-27

### Added
- Gang boxes set into walls: sneak-right-click a plain solid block with a gang box and the block
  becomes the box, keeping the wall's look, sound and drop, with the plate flush on the clicked
  face and the body and knockouts inside, where a chase in the wall links to them on its own.
  Devices, covers, locks, cords and the splice editor work as on a hung box.

## 0.102.0 — 2026-11-27

### Added
- Wiring inside the walls, built on the chaseway. Sneak while placing one and its sleeve runs
  along the face instead of through it, the way you look, through the middle of the block, with
  nothing on the wall. Neighbouring sleeves that meet join on their own into a chase; sleeves that
  cross inside a block are an elbow or a tee.
- A sleeve ending behind a fitting's free knockout (a gang box, a fixture, a pull box, a panel)
  gets a nipple to it laid for it, so a chase feeds the boxes on a wall with only their plates
  showing. This replaces the fixture-only link of 0.101.
- One pull does a whole chase: a wire pulled into a run goes on through every sleeve and run
  beyond it, in the same slot, until it comes out somewhere that is not a chaseway; pulling it out
  of any run takes it out of the chain.
- Engineer's Goggles show chases: every sleeve in a chased block draws as a translucent tube
  through the wall.

### Fixed
- Fixture parts lying wholly outside the anchor block drew ghost outlines in the block's
  selection shape (a box between the part and the anchor). Shown up by the five-block span.

## 0.101.0 — 2026-11-27

### Added
- Fixture parts turn: Rx, Ry and Rz degrees under a part's size spin it about its own centre, X
  first, then Y, then Z. Drawing, picking in the designer and the block's click shape follow.
- Designs reach two blocks each way round the anchor, five in all, instead of one; coordinates
  run from -16 to 64 and old designs fit unchanged. Wide signs and long chandeliers are possible.
- A fixture lays a nipple to a chaseway sleeve that ends behind its mount knockout, as a pull box
  does to its panel, so a run from the room beyond pulls straight through to the fixture. The
  nipple goes when either end does.

### Changed
- The designer panel is taller to fit the rotation row; swatches, hints and presets moved down.

## 0.100.0 — 2026-11-27

### Added
- Fixture designs save to files, as PLC programs do: **Files** in the designer saves the design
  under a name on your computer (`powergrid_modernized/fixtures/` in the game folder), loads one
  back, and copies or pastes it through the clipboard as text.
- The junction box of a fixture moves: a three by three grid by the name field in the designer
  puts the canopy and its knockouts at one of nine positions on the mounting face, four pixels
  apart, and the preview's ghost follows. The position travels with the design and the placed
  block.
- A built fixture in hand reopens its design: sneak-right-click it and the designer opens on it;
  Done writes the changes back onto the fixture.

### Changed
- Create: Power Plant Grid 0.1.4 crafts its own items through its own machines, so the recipes
  this mod supplied for it are gone, all but three it still has none for (the synchroscope and
  the alternator clutch and terminals). Thirteen of the old recipes named insulators that no
  longer exist and had become load errors. Pair Power Plant Grid builds older than 0.1.4 with
  0.99.2 of this mod, or update both.

## 0.99.2 — 2026-11-26

### Fixed
- Cylinder parts vanished from one side: they are drawn double-sided now and shaded no darker
  than 70 percent, so no facet is culled or lost in the dark.

## 0.99.1 — 2026-11-26

### Fixed
- Cylinder parts drew see-through: their facet normals were offset like positions, so most
  facets were wound backwards and culled.
- Floor fixtures no longer show a canopy plate under the design; the Lamp preset's base sits on
  the floor over its knockouts.

## 0.99.0 — 2026-11-26

### Added
- Chaseways hold any number of sleeves: each face has a three by three grid of positions and a
  click puts the sleeve at the nearest; click a chaseway again to add another. Chaseways placed
  in 0.97 or 0.98 need to be broken and placed again.
- Custom fixtures take a power cord anywhere on them, so a table lamp plugs into a receptacle;
  an empty hand on the body is a pull chain, on the canopy it still opens the splice editor.
- A cylinder part in the designer: a round tube along its face, for stems, arms and neon. The
  Sconce and Lamp presets use it.
- Pick block on a fixture gives the item with its design.
- Bulbs burning out in strip lights and fixtures smoke and pop as in Power Grid's own fixtures.

### Changed
- The Sign preset is a cabinet and lettering only.

## 0.98.2 — 2026-11-26

### Changed
- Backlit text lights only its lettering: a fixture gives block light and a floor glow only when
  it has an open socket, so a sign no longer lights the room.

## 0.98.1 — 2026-11-26

### Changed
- Text parts are backlit: each carries a hidden lamp holder, so a sign takes a bulb per text part
  and needs no visible socket. The Sign preset lost its socket.
- Custom fixtures light the floor below their lowest lamp while lit, as strip lights do; a
  pendant no longer lights only the ceiling block it hangs from.

### Fixed
- Strip lights and custom fixtures were nearly dark: Power Grid's bulb reports a level of 0, 1
  or 2 and both lights used that as the block light level. They now light at 10 and 15 like
  Power Grid's own fixtures.

## 0.98.0 — 2026-11-26

### Added
- Fixture designer: a Text part, lettering in the game's font on any face of its box, scaled to
  fit, full-bright when its material is glow and the lamp is on, for lit business signs. Sconce,
  Lamp and Sign preset buttons start a design over.

### Fixed
- Fixture sockets drew their bulb a block away from the socket.
- The designer's taper and colour fields no longer sit on top of the swatches.

## 0.97.0 — 2026-11-26

### Added
- Chaseway: used on a solid block's face, it sleeves that block along the face's axis. The block
  keeps its look, sound and drop and gets a conduit knockout (up to 2") on each of the two faces;
  wires pulled into one end come out of the other slot for slot, nothing to splice.
- Custom fixtures now show a canopy plate at their mount with three visible knockouts: one on
  the mounting face, for a chaseway through the block they hang from, and one on each of two
  canopy sides for runs along the surface. The designer preview shows the plate and knockouts.

## 0.96.0 — 2026-11-26

### Added
- Fixture designer: drag a part in the preview to move it (Shift-drag for in and out), click a
  part to select it, and nudge the selected part with the arrow keys and PgUp/PgDn; Ctrl resizes,
  Shift steps by four, Delete removes. Dragging empty space still turns the view.

## 0.95.2 — 2026-11-26

### Fixed
- Placing a custom fixture crashed the game: the block entity read its design before the field
  existed, and its filaments were wiped straight after being built.

## 0.95.1 — 2026-11-26

### Changed
- Strip lights draw a pair of fluorescent tubes whatever bulb is in them, lit white when the bulb
  is, and carry a knockout on each end cap. Sections in a row still join electrically.

## 0.95.0 — 2026-11-26

### Added
- The **Fixture Designer**: design lamps from boxes, cones, globes, chains and sockets in a
  three-block cube, with colours and matte, metal, glass or glow materials, mounted on a
  ceiling, wall or floor. Build turns a **Fixture Blank** into a **Custom Fixture** carrying the
  design; placed, it draws itself, takes a bulb per socket, conduit on its knockout, and lights
  its block. Step one of the designer; text and neon for signs come next.

## 0.94.1 — 2026-11-26

### Fixed
- 0.94.0 crashed on launch: the strip light's glow block borrowed the vanilla light block's
  properties, which look up a property it does not have. It has its own now.

## 0.94.0 — 2026-11-26

### Added
- The **Strip Light**: a two-foot ceiling section with one socket for any Power Grid bulb and an
  end knockout; two in a row are the four-foot two-lamp fixture and wire themselves together.
  Its light lands on the first floor below, as the factory light's does.
- The **HV Light Bulb (277 V)**, 60 W, on Power Grid's bulb physics and models.

## 0.93.0 — 2026-11-16

### Added
- The **Label Maker**: sneak-right-click to type a label, right-click anything that takes a name
  tag to print it there, as often as you like. Cleared, it prints blanks that clear labels.

### Fixed
- Splice editor: a GFCI breaker's load-neutral pin sat on top of the space's rating. The rating
  now keeps clear of both pins.

## 0.92.0 — 2026-11-12

### Fixed
- Cable tray: each leg's rails overran its corners and crossed the next leg's, and the whole tray
  sat half in the floor with its rungs buried. Rails now stand on the surface, outer rails meet at
  a corner while inner ones stop short and a plate floors the square, and a change of surface is
  closed by the depth of the tray. Cables lie on the rungs instead of in the floor.
- Tray clicks are pulled onto the line of the leg under way when within four pixels of it, so a
  run laid click by click is straight legs and square corners rather than stair-steps.

### Performance
- Conduit runs, their conductors and laid Cat6 asked the physics mod every tick whether they sat
  on a moving body; off a body they now ask once a second.
- Lettering on panels, gang boxes, cabinets and HMIs is not drawn past twelve blocks, where it
  could not be read anyway; font drawing was the costliest part of those renderers.
- Smoke and heat detectors scan for fire out of step with each other instead of all on one tick.

## 0.91.0 — 2026-11-02

### Added
- The **Cable Tray**: laid free-form like conduit, free at both ends, continued from an end or
  branched off its rails. Cat6 clicked onto a tray enters it, a second tray click leaves it, and
  the cable runs along the rails through every joined tray between in one of ten lanes. Taking a
  tray down drops its cables.

### Changed
- Cat6 reaches 90 blocks instead of 32.

## 0.90.1 — 2026-11-02

### Fixed
- Climbing on threw you straight off again after any jump dismount: the server keeps the jump
  key's last state between rides. The ladder now waits to see the key released before a jump
  counts, and clears it on the way off.

## 0.90.0 — 2026-11-02

### Changed
- Sneaking on a ladder no longer gets you off it, so sneak-clicks on gear work from the rungs;
  jump to let go instead. This is the mod's first mixin, on the player's sneak-dismount check,
  and applies only while the vehicle is a ladder.

## 0.89.0 — 2026-11-02

### Added
- **A-frame ladders** of 2, 3 and 4 m: one click on the ground stands one facing you. Climbed,
  taken down and dropped like the extension ladder.

## 0.88.0 — 2026-11-02

### Changed
- The extension ladder is orange fiberglass with aluminium rungs.
- With the feet set, the top is sighted from up to 24 blocks away, so a 15-block ladder can be
  raised from the ground.

### Fixed
- Nothing could be clicked from the ladder: the ladder itself caught every click. It is now
  picked through a chain of one-block parts along its rails, never while someone is on it, so
  clicks from the rungs reach the gear and clicks from the ground land on the ladder only where
  it actually is.

## 0.87.1 — 2026-11-02

### Changed
- The extension ladder leans at any angle; the one-in-four limit on how far out the feet may
  stand is gone. Height stays two to fifteen blocks.

## 0.87.0 — 2026-11-02

### Added
- The **Extension Ladder**: click the ground for the feet, then a pole or wall face for the top,
  two to fifteen blocks up and no flatter than one out for four up. Right-click it to climb,
  forward up and back down, sneak to let go. It is ridden rather than climbed so servers never
  take a climber for a flier. Sneak-click or punch to take it down; it drops when its ground or
  its support goes.

## 0.86.1 — 2026-11-02

### Fixed
- The crossarm runs across the pole face again, as it did before 0.86.0; that change was a
  mistake. It still sits tight on its plate and extensions still click onto either end, now
  continuing along the face, so one arm plus extensions each way is the full crossbar.

## 0.86.0 — 2026-11-02

### Changed
- The crossarm runs straight out from the pole, as a real one does, instead of along the pole's
  face. It bolts to the pole through a plate at its inner end, extensions click onto its outer
  end, and one on each side of the pole makes a through-arm. Arms placed before this update keep
  their facing and so turn ninety degrees; re-place them.

## 0.85.2 — 2026-11-02

### Changed
- The pole hardware steel (cutout brackets, crossarm plate, recloser lever) is a dark galvanized
  grey instead of the near-white that still read as a panel.
- The crossarm sits close against the pole on a thin plate rather than out on a steel cube; the
  collision shape follows.

## 0.85.1 — 2026-11-02

### Fixed
- Extending a crossarm never worked: the placement looked at the empty target spot rather than
  the arm that was clicked, so a bracketed arm went on the end instead. Clicking an arm's end now
  continues it.

## 0.85.0 — 2026-11-02

### Added
- Crossarms extend: one placed against the end of an arm continues it, bracketless, and falls
  with the arm it continues. Pole-mounted gear stands on the block above any arm block.

## 0.84.2 — 2026-11-02

### Fixed
- A crossarm facing east or west had its selection and collision bracket on the outward side,
  opposite the drawn bracket; the outline now matches the model on all four facings.

## 0.84.1 — 2026-11-02

### Changed
- Cutouts lose the steel tray and back plate that read as a white panel round them; each pole now
  sits on its own narrow bracket rail with a strap up the pole, and the collision shape follows.

## 0.84.0 — 2026-11-02

### Added
- Crafting recipes for every item of **Create: Power Plant Grid** (gauged wires, rated
  insulators, breakers and their handle, shaft and drives, transformers, clamps, synchroscope and
  alternator parts), present only when that mod is installed. The guide lists them.

### Removed
- The 0.83.0 switch stack (Switch Insulator, Switch Contact, Switch Handle, Switch Servo): Power
  Plant Grid's breakers, shaft and drives are the same gear with better models, so the two mods
  now share it. Any of the four blocks already placed disappear on load. The cutouts, the hot
  stick and the recloser stay.

## 0.83.0 — 2026-11-02

### Added
- Pole-top switches built as a stack: a **Switch Handle** or a redstone **Switch Servo** at the
  foot, **Switch Insulators** over it, a **Switch Contact** on top with a line and a load lug for
  hanging wire. The operator throws the head above it and every operator in its row across the
  line, so three stacks on a crossarm are one gang-operated switch. The insulators are the class:
  two kilovolts for the head and eighteen per insulator, beyond which the open blade flashes
  over. A handle takes a breaker lockout.
- The **Recloser**: a pole-mounted three-pole breaker that trips on the breaker curve against a
  wrench-set pickup, recloses after three seconds, tries one to four shots and then locks out
  until reset by hand or hot stick.
- The hot stick throws switch contacts and trips or resets reclosers as well as working cutouts.

## 0.82.0 — 2026-11-02

### Added
- Overhead distribution gear, sized the way a utility sizes it. **Fused cutouts** in three
  classes, 1 kV, 15 kV and 38 kV, one to three poles each (click a holder with another of its
  class for a pole more), with a line lug, a load lug and a drop-out fuse tube per pole. **Fuse
  links** from 6 A to 200 A in the K-link sizes fit any class and blow on the breaker curve; a
  blown tube drops out. A gap that sees more voltage than its class holds off flashes over and
  arcs until the line is killed. A bare hand on a live pole is a shock; the **Hot Stick** works
  a cutout from twelve blocks off, pulling a blown link, loading one from the other hand, or
  throwing the tube.
- A **Crossarm** for poles: cutouts stand on it and pole cans hang from its face.

## 0.81.0 — 2026-11-02

### Changed
- Switchgear cells: every switched unit, breaker, fuse set, switch, contactor and starter, passes
  the neutral and the ground straight through from its line side to its load side, and the
  metering unit passes the ground as well as the neutral, so a lug block under a breaker is fed
  its neutral and ground from the bars above (GitHub #3).
- Bars share a slot: a copper bus bar, a neutral bar and a ground bar go into one slot, the slot
  carrying all five conductors to every side; sneak-click hands every bar back (GitHub #2).
- The guide says plainly that a switchgear section's door takes breakers and blanks only, and
  that the cell is the modular cabinet (GitHub #1).

### Fixed
- The copper bus bar could not be mounted in a cell: it is a Power Grid wire type for the hidden
  links between cells, so Power Grid's wire hook took the click first and started a hanging wire
  from it. The cell takes the bar from that hook now (GitHub #2).

## 0.80.0 — 2026-10-28

### Changed
- The GFCI breaker works the way a real one does: its space gains a load-neutral point,
  "Circuit n N (GFCI)", beside its circuit point, the circuit's neutral lands on the breaker, and
  the breaker trips when 50 mA out on its hot does not come back on that neutral. Ground is no
  longer part of it, and one fault no longer trips every GFCI in the panel. Neutrals of existing
  GFCI circuits must be moved from the bar onto the breaker's point, or the breaker trips under
  load, as a real one would with its pigtail wired wrong.
- The 1/2" and 3/4" conduits no longer cap at four and eight wires; every size has twelve slots
  and fill alone decides, as the NEC's tables do: nine 12 AWG or twelve 14 AWG in a 1/2".
- Conduit items say what they are: an empty raceway, with wire pulled through a closed run by
  right-clicking it with any Power Grid wire. The splice editor's empty slot says so too.

### Fixed
- The condenser and air handler read their feed voltage across their own open contactor, so
  neither ever saw power and nothing ran. Both read it across a sense branch now.
- A gang box loaded from disk had none of its devices in its circuit until something rebuilt it:
  switches and receptacles were dead after a reload until a wire was re-seated or the box
  replaced. It rebuilds on its first tick.
- Punching a strut crashed the game: its outline is empty when asked without a context, for the
  tracer, and vanilla's hit particles wanted its bounds. The strut spawns none.

## 0.79.0 — 2026-10-27

### Added
- Air conditioning: a split system of a **Condenser** outdoors, an **Air Handler** indoors and a
  **Thermostat** gang device. The condenser takes L1, L2 and a 24 V call on Y and C; the air
  handler takes L1, L2 and R, C, Y, W, G; the thermostat closes R to Y, W or G against the room.
  The compressor draws fifteen amps at 240 V after a half-second start at five times that, the
  blower three, the heat strip twenty-one, and an anti-short-cycle timer keeps the compressor on
  and off ten seconds at a time.
- Refrigerant lines, the **Liquid Line (3/8")** and the **Suction Line (3/4")**, laid like conduit
  on the same tracer, strut and bender, between the units' line ports. They carry no wire and no
  knockout takes them; a port takes only its own line.
- A room: each air handler keeps a temperature that starts at the biome's, is pulled down while
  the compressor cools and up while the strip heats, and drifts back outdoors between, so the
  system cycles. Thermostats read the nearest air handler within twelve blocks, or the biome.

## 0.78.0 — 2026-10-27

### Changed
- Every breaker frame takes one row of a column per pole. The 201-400 A frame took two rows a
  pole and the 401-800 A frame three, the extra rows dead, so a 3-pole 800 A breaker filled nine
  spaces; it takes three now, like any other 3-pole. Breakers already in a panel are laid out
  afresh on load, the rows past their new span freed for other breakers.

## 0.77.1 — 2026-10-27

### Fixed
- After a reload, a breaker panel's extensions took no breakers and showed no place for them,
  and breaking and replacing an extension brought back the breakers that had been in it. The
  head's cached section count was reset to one by a field initialiser running after the
  superclass constructor had already read the real count from the block state, so the head
  believed it had twelve spaces while the state said more; the space count now comes from the
  block state every time.

## 0.77.0 — 2026-10-27

### Changed
- Padlocks open with any key. They keep their serial number, shown on the item, in goggles and
  in the message a locked gang gives, but a key is a plain item now: three iron nuggets in a
  column make two. Key cutting is gone.
- The utility lock is a seal, not a lock. It takes a new serial number every time it is fitted,
  and anyone breaks it by hand: sneak-click the sealed cabinet and it says the seal's number and
  who fitted it, sneak-click again within five seconds and the seal comes off. The cabinet then
  shows that number and who broke it, in goggles, until a new seal goes on.

## 0.76.0 — 2026-10-27

### Changed
- Locks hold against everyone, the one who fitted them included. 0.75.0 let the owner, creative
  players and operators through, which in a single-player world with cheats is everybody, so
  nothing was ever locked. A padlocked gang now does nothing for anyone, its splices stay, and a
  sealed CT cabinet keeps its splices too, even from an editor opened before the lock went on. A
  creative player can still break a locked box, which drops everything in it.

### Added
- Keys. A numbered lock or key and an iron nugget in a crafting grid cut a **Key** of that
  number, the lock or key staying in the grid. Right-click a padlocked gang or a sealed cabinet
  with its key to take the lock off. Keys of one number stack.
- The weatherproof receptacle hood swings up while a cord is being drawn out of the receptacle,
  not only once the cord is finished.

## 0.75.0 — 2026-10-27

### Added
- Weatherproof covers for gang boxes, as items that go over a fitted device. The **Weatherproof
  Receptacle Cover** hoods a receptacle gang, hinged at the top; the hood swings up while a cord
  is plugged in and shuts when it comes out. The **Weatherproof Switch Cover** goes over a
  single-pole, 3-way or 4-way switch with a lever through the plate, up for on and down for
  off, in place of the toggle; a click still flips the switch. Sneak-click takes the cover off
  before the device. Crafted from an iron plate and a nugget with a slime ball or a lever.
- Locks, each stamped with a serial number when crafted that stays with it on and off. A
  **Padlock** hangs on a weatherproof cover and locks that gang: only its owner, a creative
  player or an operator flips the switch, plugs or unplugs a cord, takes the cover or device
  out, or wrenches, picks up or breaks the box. A padlocked hood stays shut over a plugged cord.
  A **Utility Lock** seals a CT cabinet the way a utility seals a meter cabinet: no opening,
  wiring, zeroing, wrenching, picking up or breaking it but by the same people. Goggles show the
  number and who fitted it; sneak-click gives the lock back.

## 0.74.0 — 2026-10-27

### Added
- The bender moves offsets. A short jog between two legs the same way, the kind the renderer
  draws as one smooth S, is grabbed whole: tap the jog, or either long leg within three pixels
  of it, and the offset is outlined. A tap on a face then slides it along the run to where the
  tap landed, the leg before growing and the leg after shrinking by the same amount, so the jog
  keeps its shape. The green outline shows where it will land first. Grabbing the long leg itself
  still moves that leg sideways, as before.

### Fixed
- The cam-lock box's receptacles showed the wrong colours: L2 and the neutral were black, L3 and
  the ground only partly coloured. Each two-pixel receptacle took its own window of the
  sixteen-pixel ring texture, mostly the dark socket. Every face now wears the whole ring, and
  the socket is smaller so the colour carries at that size.

### Changed
- The user guide's bender section described the bender before grabs, diagonals and cuts, and a
  loaded-bender feature that went in 0.62.0. Rewritten to match.

## 0.73.1 — 2026-10-27

### Added
- Sandblasting: right-click a painted conduit run with sand (any sand, red sand too) to strip the
  dye back to bare galvanized grey. Dye comes from Power Grid's wire interaction and no dye colour
  is the mod's grey, so a painted run had no way back. Uses one sand outside creative.

## 0.73.0 — 2026-10-27

### Added
- Breakers in a panel show a flag beside the handle, the way a moulded-case breaker's window
  does: red when on, orange when tripped, nothing when off. Readable from across the room, where
  the handle alone was not.
- A conduit box goes on the underside of a ceiling tile: right-click the tile from the room below
  with a box and it mounts up into the tile, in the room, for a light, a detector or a receptacle
  under the ceiling. The top face still puts the box in the plenum as before.

### Changed
- The box on a ceiling tile wears Luna-Terra's conduit box models, turned onto the tile: the
  detailed open box, the covers, the lamp fixture, with the knockouts where they were.
- Runs leave a ceiling tile box sideways, out of the knockout, instead of climbing four pixels
  first: the tube now runs across the tiles at the knockouts' height, which is where the tracer
  put it anyway, and enters the next box square on. The vertical stub that stood off-centre at
  each knockout is gone. Runs laid before keep their legs.
- A pull station pulls by its handle. A bare hand anywhere else on the station, cover or gang
  device, opens the splice editor like any other cover, so a station can be wired after it is
  fitted. A bare hand on a gang box's frame, an empty gang, or a device with nothing to press
  (a horn strobe, a monitor module) opens the editor too, as on a conduit box.
- The splice editor lifts black and brown wires off its dark panel, so a black conductor is a
  grey line and not a hole in the drawing, lit or dimmed. Point names that ran to the width of
  the column, "Cover Orange", get their room.

### Fixed
- An offset that jogged in two directions at once, or a bender diagonal out of the plane of its
  legs, drew its straight square to the axes between two bends whose rings were not, so the tube
  stepped at both kinks. The S and the diagonal keep one turn of the octagon end to end.

## 0.72.0 — 2026-10-27

### Added
- Fire Annunciator: a gang device three gangs wide, for a 3-gang box or three gangs of a 4-gang.
  Spliced onto the initiating loop it repeats the panel's three lights and two-line display, and
  its two keys press the panel's Silence and Reset; clicking its display opens the panel's screen,
  so zones can be worked from anywhere on the loop. It reads NO PANEL until a panel's survey has
  reached it, and LINK LOST if the loop is cut.
- Monitor Module: a gang device on the initiating loop with two sense points of its own. Splice
  any dry contact across them, a flow switch, a tamper switch, a relay, a push button, and the
  panel sees it as a device. A wrench sets it normally open, tripping when the contact closes, or
  normally closed, tripping when it opens, as a supervised circuit should.
- The panel's three dry contacts are Form C: each has a supervised NC terminal beside its COM and
  NO, closed only while the panel is powered and the condition is clear, so a loss of power or a
  broken wire reads the same as the condition at a PLC or a contactor. The NO terminals and the
  jack keep their numbers, so existing panels keep their wiring.

## 0.71.0 — 2026-10-27

### Changed
- A wire's name and tape colour follow it through the splices: labelling or taping a conductor in
  one box labels or tapes every conductor spliced straight through to it, box after box. A splice
  onto a point, a bar, a device or a breaker ends the chain, so neutrals on a bar and the circuits
  in a panel keep their own names. Splicing a fresh conductor onto a named or taped one carries
  the name and the tape onto it and anything beyond it that has none yet.

## 0.70.1 — 2026-10-26

### Changed
- The fire alarm panel finds its devices along the wiring, not the conduit: it follows the
  conductors and splices out of its IDC and NAC terminals, so a box the loop never gets to is not
  listed however much conduit runs to it. A device in a box the loop passes through, but with
  nothing spliced to its own points, shows as "not wired in".
- A missing device has a Remove button on the panel's screen; it drops off the list and frees its
  address. A device the panel still reaches comes straight back at the next survey.

## 0.70.0 — 2026-10-26

### Added
- The fire alarm panel's screen: click the display on the door. It shows the state, the power,
  Silence and Reset, every device by address with its kind, name and state, and the zones. The
  arrows beside a device put it in a zone, one to sixteen, so a big room's several detectors
  count as one place; Find outlines the device's box in the world for fifteen seconds, through
  walls. Each zone takes a name. The buttons under the display still work as before.
- Zones in the PLC: FA.Z2 is 1 while any device in zone 2 is in alarm. The door's display
  alternates the device line with its zone during an alarm, and the panel's goggles show it.

## 0.69.0 — 2026-10-26

### Added
- The fire alarm panel has a network jack on its right side. A controls cabinet whose Cat6
  network reaches it reads it in the PLC: FA or FA.ALARM, FA.TROUBLE, FA.SILENCED, FA.POWER and
  FA.DRILL, and FA.n for the device at address n, 1 while that detector is tripped or that
  station pulled. A program writes FA.SILENCE and FA.RESET, which act like the buttons, and
  FA.DRILL, which puts the panel in alarm with no device for as long as it is held and resets
  it after, so a drill can run on a schedule. The door shows DRILL.

## 0.68.0 — 2026-10-26

### Added
- The fire alarm panel has three dry contacts in its splice editor, each a COM and an NO: Alarm
  closes while the panel is in alarm, Trouble while it is in trouble, Silenced once the horns
  are silenced. They switch whatever is spliced through them, a contactor coil, a controls
  cabinet input channel, a bell. Numbered after the knockouts' landings, so existing panels keep
  their wiring.

## 0.67.1 — 2026-10-26

### Fixed
- The heat detector and pull station covers, and the gang box pull station and horn strobe
  items, had no models or textures: the generators for them never ran in 0.66.0. They do now.

## 0.67.0 — 2026-10-26

### Added
- Addressable fire alarm devices. The panel walks the conduit from its knockouts every three
  seconds, box to box, and gathers every detector, pull station and horn strobe it reaches; each
  new one gets the next free loop address, 1 to 159, which it keeps. Goggles on a device show
  its kind, address and name.
- A renamed name tag on a detector box, a pull station or a horn strobe, or on the gang holding
  one, names it: a room, a stair, a door. A plain tag clears the name.
- The panel keeps a device list with each one's state: normal, in alarm, strobing, sounding,
  not spliced, or missing once a run to it is gone. Missing or unspliced devices put the panel
  in Trouble; a device gone five minutes is forgotten. Goggles on the panel list the devices that
  need attention.
- A two-line display on the door, under the lights: the state, then the first device that
  matters the way a panel prints it, "003 SMOKE KITCHEN", with a count of any more in alarm.

## 0.66.0 — 2026-10-26

### Added
- Fire alarm system, second part. A heat detector cover for the conduit box: the smoke
  detector's puck with a red ring, on the initiating loop, that trips only on fire or lava in
  the blocks beside it, for forges and kitchens where smoke is normal.
- A pull station cover for the conduit box: a red station with a white handle, on the initiating
  loop. A bare hand pulls it and the loop closes until a wrench resets it; the panel will not
  reset while it is pulled.
- Both as gang box devices too: the Pull Station and the Horn Strobe drop into any gang with the
  switches and receptacles, with Loop + and Loop - as their points. The gang horn strobe sounds
  and flashes like the cover, and a wrench on a pulled station resets it before it turns the box.
- A Ponder scene for the fire alarm panel.

## 0.65.0 — 2026-10-26

### Added
- A fire alarm system, first part. The fire alarm panel is a small red wall cabinet with four
  knockouts; through them it takes a 120 V feed and puts out two 24 V DC loops of pulled wire,
  the initiating loop for detectors and the notification loop for horn strobes, all spliced in
  its editor like any device. It watches the loops: a detector in alarm draws current and sets it
  off, a loop with nothing on it is trouble. In alarm it drives the notification loop and puts out
  a redstone signal. The left button on the door silences the horns, leaving the strobes going;
  the right resets once every detector is quiet. Three lights on the door: power, alarm and
  trouble.
- A smoke detector cover for the conduit box, on walls or ceiling tiles: trips on fire, lit
  campfires, lava or anything burning within four blocks and holds ten seconds past the last.
  Its light turns from green to red in alarm.
- A horn strobe cover for the conduit box: on the notification loop it sounds the three-pulse
  horn pattern and flashes its lens, lighting the room in bursts, from sixteen volts; from eight
  it only flashes, which is what a silenced panel gives it.

## 0.64.1 — 2026-10-26

### Changed
- A grabbed diagonal can be shortened: tap the diagonal itself and its nearer end moves to where
  the tap fell along it, mapped back onto the legs it stands in for. The green line shows it
  first. Letting go is sneak-use in the air.

## 0.64.0 — 2026-10-26

### Added
- A diagonal can be grabbed and reshaped: tap it with the bender and both ends get markers; tap a
  point on a leg and the end nearer along the run moves there, with a green line showing it
  first. Tap the diagonal again to let go.
- A diagonal can be hit where it is drawn: the hidden legs' hitboxes follow the tube, so
  sneak-clicking the diagonal takes it out and tapping it grabs it.

### Fixed
- Sharp knuckles at a diagonal's ends near a corner or a strut crossing. The bend is sized by
  its setback, not its radius, and a bend at the neighbouring corner gives way to it, down to a
  joint, as it does for an offset. An end set at the very end of a leg is taken as the start of
  the next, so each end has straight leg on its side.

## 0.63.4 — 2026-10-26

### Fixed
- A client crash in the conduit preview when the pending knockout's block was gone or not loaded
  on the client: Power Grid threw when asked for the knockout's terminal. The preview checks the
  knockout is still there, and the knockout helper answers null for a block that is not
  electrical instead of asking.

## 0.63.3 — 2026-10-26

### Added
- With a leg grabbed in the bender, the scroll wheel sets how far off the face the leg will
  land, a pixel a notch up to sixteen, instead of changing the hotbar slot. The green outline
  follows at once, and the standoff shows in the tooltip. A fresh grab starts at zero, the tube
  resting on the face.

## 0.63.2 — 2026-10-26

### Changed
- The bender's diagonal mode is gone; there is one grab. Tap a leg to grab it at that point,
  then tap a block face to move the leg there, or tap a point on another leg of the same run to
  draw the tube straight between the two points. The overlay shows the grab point, the green
  outline for a move, and a green line for a diagonal, whichever the crosshair is on.
  Sneak-click takes a diagonal out where there is one and cuts the run where there is not.

## 0.63.1 — 2026-10-26

### Fixed
- The bender answered every tap with "Aim at a leg of the run". Power Grid keeps a run's leg
  hitboxes relative to the run, and the look ray was tested against them in the level's
  coordinates, so nothing was ever hit; the same lookup has been wrong since the first bender.
  The ray is now taken into the run's frame, and the overlay's outlines are drawn where the legs
  are rather than near the world origin.

## 0.63.0 — 2026-10-26

### Added
- The bender has a diagonal mode, reached by sneak-use in the air with nothing grabbed. Tap a
  point on one leg and a point on a later leg of the same run, and the tube is drawn straight
  between the two points in place of the corners between, with a swept bend at each end. A
  green line previews it from the first point to the crosshair. Sneak-click a diagonal to take
  it out. The legs underneath stay as laid, so the hitbox follows the corners, and bending or
  cutting a run drops its diagonals.

## 0.62.1 — 2026-10-26

### Fixed
- A run routed by the tracer no longer dodges a strut in its way with a block-wide detour: the
  tracer sees through struts, as a run crosses a rail in a clamp. Players, their clicks and
  their feet still meet the rails.
- A coupling ring sits at least six pixels clear of a bend, not three.
- The bender finds a moved leg again after a fold of the legs around it, and says so when it
  cannot instead of asking you to aim at a leg. A missed tap is noted in the log.

## 0.62.0 — 2026-10-26

### Changed
- The bender works in two taps: tap a leg to grab it, then tap a block face where it should go,
  and the leg slides there, resting on that face a tube's radius off it, where the click landed
  along it. The legs beside it follow as before. A grabbed leg keeps an orange outline and a
  green one shows where the next tap would put it. Tap the grabbed leg again, or sneak-use in
  the air, to let go. The step setting is gone; the click point is the step.
- Sneak-click a leg with the bender to cut the run in two there, a cut within two pixels of a
  corner made at the corner. Both pieces are open at the cut, the wires in the run come out and
  drop, and the sticks split by length. A mistake costs the bad piece, not the whole run.

### Removed
- Picking a run up into the bender, and laying conduit from a loaded bender. The wire cutters
  take a run away, and a cut takes away a piece.

## 0.61.2 — 2026-10-26

### Changed
- Starting a run on a strut lays nothing until the next click: the first click only marks the
  clamp as the start, and the run is laid from it, leaving the clamp across the rail, when the
  next strut, knockout or point is clicked. No more three-quarter-block piece on the first click.

## 0.61.1 — 2026-10-26

### Fixed
- Starting a run on a strut did nothing: the start piece was given Power Grid's free endpoint,
  which refuses to own a wire entity, and the server threw. The piece starts with no endpoint,
  as a flipped run does.

## 0.61.0 — 2026-10-26

### Added
- A conduit run can start on a strut. With no run pending, a click on a strut lays a short piece
  clamped in the slot, crossing the rail six pixels either side and open at both ends; the run
  carries on from the far end, and the near end takes a continuation later when the run is clicked
  there. Racks can be laid ahead of their panel.

## 0.60.1 — 2026-10-26

### Fixed
- 3/4" conduit sat half a pixel off a strut's rail while 1/2" sat right. The clamp seat is three
  pixels plus the tube's radius off the mount, exactly 4.0 for 3/4", which the pixel grid rounds
  to 4.5, and that half pixel was just over the slot nudge's limit. The seat part of the nudge
  is judged on its own now.

## 0.60.0 — 2026-10-26

### Changed
- A strut forces the run's direction through its clamp: the last leg into a clamp always crosses
  the rail, from at least six pixels off its centre line. A run arriving head on at the mount, or
  along the rail, steps off to the side the click is on and comes back across, as a box offset at
  the start, so a run can no longer stop dead against a rail or climb along it from a clamp. The
  open end at the clamp points across the rail, and the next leg leaves that way.

## 0.59.10 — 2026-10-26

### Fixed
- A one-pixel jog laid by an earlier version and since cancelled by the knockout and slot
  centring was still drawn as an offset of no width, a small defect at the stub. It draws as one
  straight now. Re-laying the run drops the jog from its legs altogether.

## 0.59.9 — 2026-10-26

### Changed
- The goggle tooltip stays off while conduit or a bender is in either hand, so a panel's block of
  lines no longer covers the spot the next click goes to.

### Fixed
- A knockout's four-pixel stub was slanted by the knockout's centring, which moved only its far
  end; the whole stub moves now and the long leg before it takes the pixel.
- A run closing on a knockout within a pixel of its own line no longer lays a one-pixel jog at
  the box, which showed as an S right above a gang box. The grid could put the two a whole pixel
  apart when their true centres were a fraction apart.

## 0.59.8 — 2026-10-26

### Fixed
- A leg of a pixel or two between two long legs square to each other, left by grid rounding at a
  knockout, was drawn as a pair of sharp joints, a lump at the corner before the stub. Such a leg
  is absorbed and the two long legs meet in one bend at its middle.

## 0.59.7 — 2026-10-26

### Fixed
- Bends, offsets and couplings sat off a leg that had been drawn into a strut's slot, by up to a
  pixel, since only the straight moved. The run is now drawn from one set of corner points that
  carries the knockout and slot shifts, and everything on it follows the same line.
- Elbows are swept in more chords, so a fat tube's bend is round rather than a few flat facets.

## 0.59.6 — 2026-10-26

### Fixed
- A run arriving at a strut's mount, up a wall to a ceiling strut, made its sideways jog to the
  slot at the corner, leaving the elbow off the leg with sharp joints. The jog is made at the
  start of the leg now, a box offset, and the corner is two clean legs.

## 0.59.5 — 2026-10-26

### Changed
- A run that meets a strut's mount square on, up a wall to a ceiling strut say, carries on to the
  tier's depth before it turns, so it comes round the corner even with the strut instead of
  turning first and climbing to it. A run that arrives along the rail moves onto the rail's line
  first and then along it.
- Couplings are lighter: a quarter pixel proud and barely darker.

### Fixed
- Jogs under a pixel are not laid at all. A knockout at 11.3 starts a run on the pixel grid at
  10.5, and the one-pixel sidestep that laid to reach the slot at 11.3 showed as an S off the
  panel; the renderer draws such a leg in its slot. A first leg drawn from its knockout's true
  centre is only pulled into a slot within half a pixel of it, so it is never pulled one way at
  the knockout and the other at the strut.

## 0.59.4 — 2026-10-26

### Fixed
- A kick between two short legs was drawn as two sharp knuckles when a neighbouring bend left
  no room for the offset; the bend now gives way to the offset instead. A run to a strut close
  to its knockout kicks out right off the stub rather than laying a leg too short to draw well.

## 0.59.3 — 2026-10-26

### Changed
- A covered breaker panel has a dead front: a plate over the interior that the breakers stand
  through, so the bus bars and rails are hidden with the door open as well as shut. Take the cover
  off to see the bars again.

## 0.59.2 — 2026-10-26

### Fixed
- Runs sit dead on a strut's straps. The slots lie where a panel's knockouts do, a fraction of a
  pixel off the pixel grid a run's legs are laid on; a leg through a clamp is now drawn in its slot,
  as a run's ends already are in their knockouts, and a jog under a pixel is not laid at all.

## 0.59.1 — 2026-10-26

### Fixed
- A run clipped to a raised or double strut hugs the wall on the way there and kicks out to the
  tier six pixels short of the rail, instead of kicking out at the knockout and running the whole
  way off the wall.

## 0.59.0 — 2026-10-26

### Added
- Name tags label a breaker panel's door and a controls cabinet's door: a nameplate on the front,
  and the name in the goggles. An open panel door shows the circuit directory on its inside, every
  space's number with the label of the breaker in it, odd left and even right, the main at the top.
- Strut turns with a wrench, and a strut placed on the outer face of a raised or double strut
  stacks a tier further out: it takes the direction and slots of the one behind, and a post ties
  the two.

### Fixed
- A run clipped to strut crosses the rail square: it goes out to the tier first, along the strut
  to its slot, then across the rail, instead of ending with a jog along the rail inside the strut.
  From one strut to the next parallel strut it carries straight on, to the slot in its own line,
  so a rack across several struts no longer kinks at each strut; the click need only land on the
  strut.

## 0.58.0 — 2026-10-26

### Changed
- Conduit is galvanized grey now, the grey of the boxes and panels, with a quieter grain, and
  wears a coupling ring every three blocks along a run, as EMT does every stick.
- Two knockouts on one line with nothing solid between them get one straight piece at any
  distance, not only within a metre, so a run across a room no longer climbs over a girder in its
  way. The preview shows the straight piece.
- Goggles say less: one line for a gang box's gangs, the bulb's name and its watts on one line,
  the splice count alone, and the knockout size only while sneaking.

### Fixed
- A lit bulb's goggles said 0 W: the figure was never sent to the client. It is, now.
- The open conduit box's back face fought with its interior; the interior sits a touch in front.

## 0.57.0 — 2026-10-26

### Added
- Stacked strut. Click a strut with another strut and it gains a second rail eight pixels out on
  a post, a tier that holds a second row of runs in front of the first, with its own slot straps.
  Click again and the lower rail comes away, leaving the raised rail on its post; again returns a
  single. A conduit click lands on the rail nearer the click. Eight pixels is a rail and a 4" tube,
  so two tiers fit a block with any size on both. A double drops both struts.

## 0.56.0 — 2026-10-26

### Changed
- Strut clamps runs in slot patterns, each slot marked by a strap across the rail in the colour of
  the size it takes, so you can see where a click will land. Sneak-click with an empty hand to cycle
  the pattern: six 2" at a breaker panel's six positions, the default, which lines up with a wire
  trough; four 3"; two 4"; or eight for 1/2" and 3/4". Runs already clipped stay where they are.

## 0.55.2 — 2026-10-26

### Fixed
- Breaking a trough section did not shorten its row: the section looked its row up from its own
  position after it had already become air. The head now shortens and the sections to the right
  drop, as intended.

## 0.55.1 — 2026-10-26

### Changed
- The wire trough's face patterns are six 2" at a breaker panel's six positions, which is the
  default, twelve 3/4" in two rows, four 3", or two 4". A face holds up to twelve knockouts now,
  which changes the row's terminal numbering: a trough placed before this release has to be
  taken up and placed again.

## 0.55.0 — 2026-10-26

### Changed
- Breaker panels have six knockouts along the top and six along the bottom, and extensions six
  along the bottom. The two new ones on each edge are numbered after everything the panel already
  had, so saved wiring keeps its places; the original four moved inward by up to a pixel to make
  the six even, so a run laid on one before this release may sit a pixel off its mark until it is
  laid again. Knockouts read 1 to 6 left to right.
- The wire trough no longer lays nipples to a panel by itself; run conduit between them by hand.
  Its goggles list each section's knockout patterns, and a sneak-click on the lid says how to
  change them.
- The controls cabinet's editor makes its rail wide enough for the longest module name, so a
  module reads whole instead of being cut short.

## 0.54.1 — 2026-10-26

### Fixed
- A trough over or under a panel laid its nipples and lost them again every second, which made
  the editor blink: the nipple's own check only accepted a pull box with a panel head. It accepts
  a trough section too, and a panel extension at the panel end.

## 0.54.0 — 2026-10-26

### Added
- **Wire Trough** (iron plates). A gutter on the wall that conduit lands on from above, below and
  both ends, spliced inside like a pull box. Troughs placed to the viewer's right join the row, up
  to six sections, one host and one editor for all of it. Each top and bottom face chooses its
  knockouts with a sneak-click: two 2", four 1" or eight 1/2"; the ends take 4". A section over
  or under a breaker panel, or under its last extension, lays 1" nipples to the panel's knockouts
  by itself, as the pull box does.
- Knockouts carry a landing count. The trough has twenty-four per knockout, everything else keeps
  twelve, so nothing in a saved world moves. 2-1/2", 3" and 4" conduit carry 18, 24 and 36 wires
  where both ends have the landings for it, and a fitting's own count elsewhere.

### Fixed
- Gang boxes, switches, sockets and every other four-way block showed their outline and
  collision a quarter turn off on floors and ceilings. Power Grid's helper turns the shapes one
  step differently from the terminals there; the shapes now go through the same frame as the
  terminals and models.
- A cord in a gang box receptacle comes out in the hand with an empty-hand click on that gang,
  as on a socket; wire cutters are no longer the only way.

## 0.53.10 — 2026-10-25

### Fixed
- Gang box cord plugs drew on the wrong side of the plate: the per-gang endpoint's plug facing is
  the way the plug points out of the socket, and 0.53.9 gave it the way in.

## 0.53.9 — 2026-10-25

### Changed
- A gang box takes a cord in every receptacle gang. Each gang is its own cord endpoint, landing on
  that gang's line and neutral, three pixels off the plate with the plug drawn into it, so a box
  of three receptacles takes three cords. A cord plugged into a gang box before this release
  comes loose and drops; plug it in again.
- The splice editor shows a wire's label beside its number, in yellow, without hovering.

### Fixed
- Right-clicking a run with an empty hand printed nothing once a wire was pulled through it: the
  chat line choked on an unlabelled wire. The contents list prints again.

## 0.53.8 — 2026-10-25

### Fixed
- Runs laid in several clicks got a joint at the corner where one click's legs met the next.
  The wall clearance ran over the new legs alone and held the first of them still as if it were
  a knockout stub, so the kick landed on that corner as a one-pixel step. A run that grows or
  closes is now cleared off its walls as a whole, old legs and new, so only the real stubs stay
  put and the kicks land at the knockouts.

## 0.53.7 — 2026-10-25

### Changed
- Two knockouts within a metre of each other get one straight piece of conduit between them, an
  offset nipple, drawn straight from one knockout to the other however they are offset, with no
  routing, stubs or kicks. The preview shows the straight piece. A box beside a panel, two boxes
  on a wall a block apart, a socket under its box: all one clean piece now. Bending such a run
  with the bender turns it back into a routed run.

## 0.53.6 — 2026-10-25

### Changed
- The splice editor lists only the wires actually pulled through each run, not every empty slot,
  and each knockout's name carries the run's size and fill, such as "Left knockout (2", 3 of 12)".
- Breaker panels and their extensions take conduit up to 4"; their knockouts wear the black 4"
  mark. The disconnect stays at 2".

## 0.53.5 — 2026-10-25

### Fixed
- Knockouts a few pixels apart in two or three directions, such as a box beside a panel, drew
  their run as a stack of cube joints. An offset now runs through any sequence of up to four short
  legs between two legs the same way, sideways in two directions and inline steps included, as
  one diagonal with a bend at each end.
- Where a joint still has to be sharp, it is three short lengths of tube through the corner
  rather than a cube, so nothing stands out past the tube.

## 0.53.4 — 2026-10-25

### Fixed
- The cord plug on a receptacle cover drew on the wrong side of the face. Power Grid draws the
  plug three pixels along the block's facing with its prongs that way, which is into the socket
  on its own blocks because their facing points into the mount. The Conduit Box's facing pointed
  out of the mount, so the plug stood off the face, prongs outward. The box's facing now points
  into its mount like every other fitting; models, terminals, shapes and the bulb turn with it.
  Boxes in existing worlds turn themselves round once when their chunk loads, so nothing moves.
- Gang boxes on walls were upside down by default; they mount upright now, first gang on the
  viewer's left. A gang box takes one cord, on its first receptacle: Power Grid allows one cord
  socket per block.

## 0.53.3 — 2026-10-25

### Fixed
- Notched corners where a run turned. A leg pushed off its wall took its kick right at the corner
  with the leg it turned into, as one or two pixel-long legs that drew as a notch. The legs either
  side that run across the push now move with it, so the kick lands where a leg runs along the
  push and takes it up in its length, or at a knockout as a box offset, never on a corner.
- A kick in two directions at once, such as off a floor and off a wall together, draws as one
  diagonal offset rather than two notches. A corner too tight for any bend is filled with a cube
  instead of showing the gap between the two legs' chamfers.

## 0.53.2 — 2026-10-25

### Changed
- Runs stay on the wall. After tracing, every leg that would sink into a solid face beside it is
  slid out to where the tube just touches, with a kick at each end of the leg: out of a knockout
  that is a box offset, along a run it is the offset an electrician would bend. Legs under eight
  pixels are left alone. The preview shows the same route.

### Fixed
- The receptacle's cord point takes the face centre from the terminal's own rotated shape, so it
  is in front of the receptacle on every facing. 0.53.1 had it mirrored on some.

## 0.53.1 — 2026-10-25

### Fixed
- A cord plugged into a receptacle cover hung beside the box on every facing but north. Power
  Grid's rotated terminal keeps its origin in the north frame; the socket point is now worked out
  in the box's own frame, three pixels in front of the receptacle face whichever way it faces.
- Hooks and stray stubs at the ends of runs: the tracer could overshoot a knockout's stub point
  and the stub come back through it. A laid run now folds such legs together, and the preview
  shows the folded route.
- The bender refused to bend a run's first or last straight ("the stub stays put"): Power Grid
  merges the knockout stub into that straight, so the guard caught the whole leg. The first and
  last four pixels stay; the rest of the leg bends.

## 0.53.0 — 2026-10-25

### Changed
- The splice editor is a schematic of the box instead of rows of pins. Knockouts with runs stand
  in two columns, left and right, where they are on the box. A breaker panel shows its main, its
  two columns of breakers with a lug pin on the outer edge of each space, and a neutral bar on the
  left and a ground bar on the right with a landing slot per wire, so neutrals no longer pile onto
  one pin. A controls cabinet shows its supply and its rail, one box per module with its channel
  pins on the sides. Every other host is a plain column. Wires run through a duct down each side
  and a gutter above and below, each in a lane of its own, so nothing crosses that does not have
  to. Breakers show their rating and state; empty spaces and empty rail slots show as such. The
  window scrolls when a panel is taller than the screen. Clicks, landing, recolouring and
  labelling work as before; nothing about the stored wiring changed.

## 0.52.2 — 2026-10-25

### Fixed
- The Conduit Box models render with cutout transparency, so the open parts of Luna-Terra's
  textures (her work, as are all the box textures and cover models since 0.52.1) show through
  instead of filling in grey.
- The light and receptacle covers' two pole terminals sat where the old node nubs were, which
  her covers no longer draw, so their wiring outlines floated in space. They are screw terminals
  beside the fixture and the receptacle now, drawn on the plate, line on the right and neutral on
  the left. The Conduit Socket's outline is its cord socket and stays.

## 0.52.1 — 2026-10-25

### Changed
- The wall Conduit Box wears Luna-Terra's models: a detailed 32x32 texture, an open box with a
  bezel and interior, a blank cover with keyhole screws, the node plate, and a lamp fixture for
  the light covers. The receptacle cover uses her blank cover under our receptacle face. The
  body, nub grid and knockout positions are unchanged, so nothing about placement, terminals or
  existing runs moves; the knockout marks are still drawn from the terminal geometry. The ceiling
  tile box keeps the old look for now.

## 0.52.0 — 2026-10-25

### Added
- Conduit routes across devices. While a run is pending, a click on any electrical block that is
  not a hub, a panel, a terminal cabinet, a gang box, routes the run across its surface like a
  plain block; only landing needs a hub.
- A Ponder scene for the Conduit Box: knockouts, laying a run, pulling wire, and the bender.
- The bender outlines the leg under your crosshair, says which leg moved and which way on every
  click, and starts at a 2 px step.

### Changed
- Conduit is an octagonal tube with a brushed galvanized texture running along it, so it reads
  as steel rather than plastic raceway.
- A short sideways jog between two legs the same way, such as between knockouts a pixel or two
  apart, is drawn as one smooth offset instead of two elbows.

### Fixed
- The placement preview matches the run: it includes the knockout stubs at both ends and traces
  from where the real run does.
- Runs meet their knockouts dead centre. Power Grid snaps run ends to pixel centres, and a
  knockout centred on a whole pixel was half a pixel off that; the first and last straights now
  start and end on the knockout's true centre.

## 0.51.2 — 2026-10-24

### Fixed
- Runs hug their wall again. The wall-lift leg from 0.50.5 fired for 1-1/2" and up because its
  half-pixel safety margin tipped every size over the line, and the one- or two-pixel jog it put
  in made a lump of joints at each knockout. Tube above 1" now sits a fraction of a pixel into
  its wall, as it did before, which is what flush looks like.
- The connector collars at the ends of a run are gone; the tube enters the knockout at its own
  size, as asked.

## 0.51.1 — 2026-10-24

### Fixed
- Conduit is drawn by the mod's own tube renderer now instead of Power Grid's segment call. The
  stripes along straights were Power Grid tiling its banded wire texture down each leg; straights
  are a flat-shaded tube now. The stacked and offset pieces at corners were the knockout stubs and
  wall-lift legs being cut to nothing by the bend allowance and leaving only their elbow cubes;
  a leg is now drawn exactly between its elbows, and a corner with no room for a bend gets a
  plain joint. Elbows are swept quarter circles in the tube's own section, so there are no gaps
  or steps, and each end wears a short connector collar at the knockout.

## 0.51.0 — 2026-10-24

### Added
- **Conduit Bender** (an iron plate over two iron ingots on the diagonal). Click a leg of a laid
  run to slide it one step away from the face you clicked. The legs either side grow or shrink to
  follow, a leg that shrinks to nothing goes, and a push across a leg on another axis puts in a
  new corner, so offsets, kicks and saddles take a few clicks. Sneak-use in the air cycles the
  step through 1, 2, 4 and 8 px. Sticks are taken from or handed back to your inventory as the run
  changes length, and the wires inside follow the new path. The stubs into knockouts never move.
- Sneak-click a run with the bender to pick the whole run up: sticks and wires, colours and
  labels. The loaded bender lays conduit like the conduit item, spending its own sticks first, and
  when the new run closes on a knockout the wires go back in; a wire that no longer reaches is
  handed back. Sneak-use in the air hands a held run back as items.

## 0.50.5 — 2026-10-24

### Fixed
- Corners on thick conduit still met in a sharp joint with the elbow lost inside it: Power Grid
  draws every segment half a tube longer at both ends, so the cut at a corner now takes that half
  as well as the bend radius. Bends go up to six pixels on big tube.
- Conduit sank into the wall behind a box: the run's centre line sat at the knockout's depth, a
  pixel and a half off the wall. A run now steps off the wall by what its tube needs right after
  the knockout, and steps back before the far one, on strut legs too.

## 0.50.4 — 2026-10-24

### Fixed
- Elbows on thick conduit poked out past the tube: the bend was three turned boxes whose corners
  stood proud of the straights' square section. It is a stepped arc of axis-aligned cubes the
  tube's own size now, the way a curve is drawn in blocks. Corners with under a pixel of room, or
  a reversal, stay sharp joints instead of drawing a blob.

## 0.50.3 — 2026-10-24

### Fixed
- Conduit straights were black: Power Grid's segment call takes the colour in its fourth slot and
  the entity id last, for its texture tile, and the renderer had those swapped since 0.50.0.
- Gaps between a straight and its elbow: each straight now runs half a pixel into the bend.

## 0.50.2 — 2026-10-24

### Changed
- Knockout marks stand a third of a pixel off the body instead of a twentieth, so they show as a
  coloured sliver on each edge when a wall box is seen from the front.

## 0.50.1 — 2026-10-24

### Fixed
- Conduit straights drawn black against a wall: the renderer lit each straight from its centre
  line, which sits inside the wall's block. It takes the brightest of the surrounding blocks now,
  as Power Grid does.

### Changed
- Bend radius is one and a half tubes, never under two pixels nor over four.
- New conduit is silver.

## 0.50.0 — 2026-10-24

### Changed
- Conduit corners are real elbows: each straight stops short by the bend radius, two and a half
  tubes or half the shorter leg, and a quarter-circle elbow in the tube's own thickness fills the
  corner. The corner couplings are gone; the end connectors stay.
- Knockout hitboxes are flat like the knockouts now, so the block outline no longer shows boxes
  standing off the body. Clicks on the mark still land on the knockout.

## 0.49.0 — 2026-10-24

### Added
- **Strut Channel**: a 3 px rail on any face with a clamp every four pixels. A pending conduit run
  clicked onto it goes straight to the clamp in square legs, no path finding, across the strut
  first and along it last, and stays one piece over any number of struts until it closes on a
  knockout. Parallel runs take the clamps side by side.

### Changed
- Knockouts on every block are flat marks in the trade-size colour instead of boxes standing a
  pixel off the body: conduit boxes, switches, sockets, gang boxes, pull boxes, panels, cabinets,
  gear cells, drives, transformers and the rest. The hubs' hitboxes and terminals are unchanged.

### Fixed
- The inspector asset generator wrote the pre-1.21 looting function for the push broom's loot
  table, undoing the 0.39.0 fix whenever it was run.

## 0.48.8 — 2026-10-24

### Changed
- Conduit runs leave and enter a knockout dead centre and square: a four-pixel straight stub along
  the knockout's face normal at each end, and the tracer only routes between the stubs. No more
  tubes a pixel off the knockout's centre line or stopping short of the box. Runs continued from an
  open end keep their line; the ceiling tile box's runs still leave upward.

## 0.48.7 — 2026-10-24

### Changed
- Each end of a conduit run has a connector exactly the tube's size, flush with it, where it
  enters the knockout; corners keep their slightly proud coupling.

## 0.48.6 — 2026-10-24

### Fixed
- Conduit couplings at the ends of a run were a pixel proud of the tube, which on 1-1/2" conduit
  made five-pixel cubes that hid a box's terminals. Ends get no coupling, since the knockout is the
  fitting there; corners keep one, half a pixel proud.

## 0.48.5 — 2026-10-24

### Fixed
- A power cord in a conduit box's receptacle plate ended inside the box. Power Grid sets the cord's
  end three pixels against the block's facing, which on its sockets points into the mount; the box's
  points out of it, so the socket origin now compensates and the plug sits in front of the face.
- The settings screen's label column fits its widest label; "Mode (bridge / relay)" no longer runs
  under the box.

### Changed
- A gang box placed on a wall starts with its gangs running across instead of standing on end.
  Floors and ceilings keep following the player's facing; a wrench still turns it.

## 0.48.4 — 2026-10-24

### Fixed
- The bulb in a light socket was drawn inside the box: Power Grid's bulb model stands up from its
  base, not down from the top. It now sits on the holder and points out of the socket.

## 0.48.3 — 2026-10-24

### Fixed
- Fitting a bulb in a light socket crashed: the bulb's state loader reaches for the filament wire,
  which the socket only made once a bulb was in. The socket always carries the wire now, open
  until a bulb is fitted, and bulb data read before the wire exists waits for it.

## 0.48.2 — 2026-10-24

### Fixed
- A power cord plugged into a gang box hung from the middle of the plate. The box's state now names
  the gang of its first receptacle and the cord plugs into that face; a box with no receptacle
  takes no cord.

## 0.48.1 — 2026-10-24

### Fixed
- Placing a gang box crashed: its device arrays were made by field initialisers, which run after
  Power Grid's base constructor has already asked for the circuit. They are made on first use now.

## 0.48.0 — 2026-10-24

### Added
- **Gang Boxes**, 1 to 4 gangs at four pixels a gang, taking device items: Single-Pole Switch,
  3-Way Switch, 4-Way Switch, Push Button, Duplex Receptacle and Blank Insert. Devices fit and come
  out with a click, switches flip, buttons let go, and every device's points sit in the splice
  screen by gang; nothing lands by itself. A cord in the plate reaches the first receptacle. The
  old Conduit Switch, Socket, Button and 3-Way blocks remain and craft into their devices.

## 0.47.2 — 2026-10-24

### Fixed
- Breaker panels and the controls cabinet showed the knockout outlines of extensions they did not
  have while wiring. The terminal collection is built per section count now, with the absent
  extensions' terminals as specks, the same cure as the conduit box in 0.47.1.

## 0.47.1 — 2026-10-24

### Fixed
- Placing a Conduit Button or a 3-Way Conduit Switch crashed: neither had a contact resistance.
- A conduit box showed the outlines of all twelve cover nubs and the receptacle face while
  wiring, whatever plate it wore or none. Power Grid's overlay draws every terminal in the
  block's collection, so the collection now carries, per cover, only what that cover exposes.

## 0.47.0 — 2026-10-24

### Added
- **Light socket covers take Power Grid's bulbs**: the standard bulb, the LV bulb, grow lamps and
  neon tubes, with their own filament, warm-up, burnout and light level, drawn in the socket.
  Right-click with a bulb to fit it, sneak-click to take it out. A socket without a bulb is dark;
  sockets from earlier versions keep a standard bulb.
- Conduit runs show a coupling at every corner and both ends.

## 0.46.0 — 2026-10-24

### Added
- **Conduit Button**: the conduit switch that lets go, closed for half a second per press.
- **3-Way Conduit Switch**: common and two travellers; two of them light a hall from either end.
- **PLC Time of day** block: day tick, hour and a Day bit.
- **Redstone Port input**: the redstone reaching a port is tag `RI<n>` for the PLC.

### Fixed
- Landing terminals inside boxes, switches, sockets, disconnects, pull boxes, panels and gear
  cells were one-pixel cubes that drew a phantom outline while wiring; they are specks now.
- A click within a pixel of a conduit box cover nub lands on the nearest nub, so the middle
  nubs take a wire without pixel hunting.
- A conduit started from a box on a ceiling tile leaves it upward instead of diving into the tile.

## 0.45.1 — 2026-10-24

### Fixed
- A breaker panel came back from a reload unaware of the extension under it: cover, splice screen
  and tooltip saw one section while power still flowed through the lower runs. The section count
  is now read from the block state every time, and the head checks the blocks below it every lazy
  tick and puts the state right if they disagree.
- Pulling a new wire through a run on a conduit switch or receptacle no longer re-lands line and
  load over the splices made by hand: only new, unspliced conductors land, and only on free points.
- Breaking a device at one end of a conduit run left a ghost run with a hitbox at the other device.
  The run comes down with its wires like a conduit should.
- The pole transformers' network jack sat on the neutral tap; it is below the LV taps now.

## 0.45.0 — 2026-10-24

### Added
- **Radio mode**: bridge (the default, networks merge over the link) or relay (only network
  messages cross, hop counted, components and peripherals stay home), set on the radio's screen or
  by computers with `setMode`. Either end in relay makes the link a relay. OpenComputers relays
  between the radio's component node and an air-side node; CC: Tweaked repeats modem packets
  between the two wired networks.
- **Cell Card**: a SIM for a computer. In an OpenComputers card slot it is the `cell_card`
  component, a roaming client of its carrier that joins the nearest covering sector with a seat and
  hands over as it moves; on a CC: Tweaked pocket computer it is a `modem` whose packets go through
  the towers, so rednet works anywhere in coverage. Right-click a radio with it to take the carrier;
  relay by default, sneak-click the air for bridge. Cards take sector seats like omnis.

## 0.44.1 — 2026-10-24

### Fixed
- Conduit switches, receptacle sockets and RF connectors forgot which conductors were landed on
  their points across a reload and landed the run's first conductors again, so a switch spliced
  line and load by hand came back shorting line to neutral through the default landing. The
  landing record is saved now, and a save from before this version keeps the splices it has.
- The Ponder scenes faced away from the camera; the plots are turned round.

## 0.44.0 — 2026-10-23

### Added
- **Ponder**: hold W on a breaker panel, a radio or an antenna for a scene. Three to start: the
  breaker panel (main, branches, a load, the cover), a point-to-point dish link, and a carrier of
  a sector and a cell client. Two index pages, Power Distribution and Radio Links. The plots are
  generated from `tools/gen_ponder_schematics.py` and the text keys from `tools/gen_ponder_lang.py`.

## 0.43.0 — 2026-10-23

### Changed
- Three-phase pump and motor windings take their inductance from a nameplate power factor at
  60 Hz (pump 0.85, motor 0.9) instead of Power Grid's DC motor time constant, which gave them a
  power factor of 0.26 and left the pump crawling at 120 V until kilovolts were applied. The pump's
  inductance falls with its stages like its resistance, so stages no longer slow it. Pump winding
  260 Ω: a one-stage pump at 120 V a phase draws 120 W real and sits at the speed cap. The motor's
  load-following resistance is solved with the reactance in, so it draws what its stress is worth.
- Sector reach scales with beamwidth: the configured reach is at 120°, a 30° panel reaches twice
  as far and a 180° one 0.82 of it.
- Omni (cell) antennas reach 500 blocks by default, down from 2000. A link needs both ends within
  reach, so this is the radius a tower serves. Existing config files keep their `cell_range`.

## 0.42.1 — 2026-10-23

### Fixed
- Opening a breaker panel's cover crashed the game on every frame ("Not building!") and kept the
  world from loading again while the panel was in view. The panel renderer took its breaker buffer
  before drawing the door, which closed that buffer. Present since the cover arrived in 0.38.0; a
  world hit by it loads again with this version, nothing to repair. The switchgear and gear cell
  renderers took the same fix.

## 0.42.0 — 2026-10-22

### Added
- **Coverage survey** on the Alignment Scope: sneak-click any antenna and its coverage is drawn in
  the world for a minute, wherever you go. A sector is a cage of lines along its beam edges, its aim
  and its 45° tilt limits with arcs at each quarter of its reach; a dish is its 1° cone; an omni a
  ring at its reach. Drawn at the radio's real reach through that coax run.

### Changed
- Sector antennas reach 1000 blocks by default, down from 2000. Dishes and omnis stay at 2000. A
  config file written by an earlier version keeps its own `sector_range`.

### Fixed
- Hovering the Three-Phase Pump in an inventory crashed the game ("not found in any resistance
  providers"): Power Grid's pump tooltip asked for a single resistance the three-winding pump does
  not have. The pump now shows its winding per phase, rated voltage and full-load draw.

## 0.41.0 — 2026-10-22

Radio links, wireless metering, and a round of fixes found in play.

### Added
- **Coax Cable**: a hanging cable between coax ports, radio to antenna, up to 64 blocks a span.
  Reach falls with the length of the run (full to 16 blocks, half at 64).
- **Cable Hanger**: a bracket of eight pass-through clips for coax or Cat6, so eight feeds run
  up one tower leg in a column. Mounts on any face.
- **Radio**: the indoor unit with a line and neutral (50 W), a Cat6 jack, a 1" knockout and a
  coax port. Its role comes from the antenna on its coax. Typed link ID on a sneak-click screen.
- **Dish, Sector and Omni Antennas**: passive, one coax port, floor, wall or ceiling mounted. The
  dish and panel are drawn turned to their aim. Dishes pair with the nearest same-ID dish aimed
  back at them inside a 1° beam; sector and omni radios with one ID form a carrier, an omni
  joining the nearest covering sector with a seat and roaming as it moves. Links join the two
  radios' Cat6 jacks exactly as a cable would, so OpenComputers and CC: Tweaked networks merge.
  Antennas on Sable bodies use their live position.
- **Alignment Scope**: clip it on one antenna and then the other and both are sighted in on each
  other; sneak-click a dish to sight it on its nearest partner.
- **Meter Antenna**: a module for the CT cabinet. Right-click a cabinet with it and the cabinet
  reports its four channels every ten seconds under a meter ID and a utility, nothing to wire.
- **Meter Collector**: the head end. Hears every meter of its utility within 2000 blocks of its
  antenna and hands the last reports with their age to computers as `powergrid_collector`, raising
  `meter_report` as they come in. Store and forward; no billing in the mod.
- Computers: `powergrid_radio` and `powergrid_collector` on both CC: Tweaked and OpenComputers.
- Config section `radio`: every reach, the dish beam, seats per sector, coax lengths, line of
  sight (off by default), meter range and report interval.

### Fixed
- Terminals built from a pixel box were sixteen times too big and far off the block, which broke
  the lugs and knockouts of the switchgear cell, the bus duct feed and plug-ins, the rectifier,
  the capacitor bank and the three-phase pump. All now sit where their models show them.
- The three-phase pump's lugs are the motor's size on a proper terminal box, its vertical shapes
  follow its model, and its body carries flow arrows that flip with the phase sequence.
- The three-phase pump's windings are 360 Ω a phase, so a one-stage pump draws 120 W at 120 V and
  sits at Power Grid's speed cap instead of wasting 1.8 kW.
- A Cat6 and a coax on one radio or collector no longer refuse each other as "port in use".
- The panel cover closes on a sneak-click on any empty space, not only the frame margin.

## 0.40.0 — 2026-10-22

### Added
- **Rectifier**: a six-pulse diode bridge in a wall cabinet, L1, L2, L3 in and DC + and − out,
  with a wrench-set smoothing capacitor, built from Power Grid's own diode and capacitor elements.
- **Capacitor Bank**: three capacitors in delta behind a handle, 10 to 5000 µF each, for power
  factor correction on the fork's AC.
- **Three-Phase Pump** and **Pump Stage** (AC build): Power Grid's pump on three windings, steady
  on AC, reversed by the phase sequence. Each stage adds the pump's range again at the same flow.

### Fixed
- The bus duct family and the switchgear cell were missing from the pickaxe tag.

## 0.39.0 — 2026-10-21

### Added
- **PID** block for the PLC, with anti-windup and gains per second.
- Switchgear cells: **Combination Starter**, **Metering Unit**, **Ground Bar**; a fifth ground lug
  on lug blocks; bars burn out past 2000 A; cells are `powergrid_gear_cell` to computers.
- **Bus Duct Plug-In Breaker**: the plug-in disconnect with a wrench-set 3-pole breaker handle.
- **Receptacle Cover** for conduit boxes: power cords plug into it.
- **Ground**: every breaker panel has a Ground point bonded to its neutral, goggles show ground
  fault current, and the **1-50 A GFCI Breaker** trips on 50 mA of it.
- The electrical inspector checks the code while reading the card: an unbonded panel ground or a
  lug block without a ground bar fails the visit.

### Fixed
- Push broom loot table used the pre-1.21 looting function name.

## 0.38.0 — 2026-10-19

### Added
- **Bus Duct**, **Bus Duct End Feed** and **Bus Duct Plug-In Disconnect**: L1, L2, L3 and N from
  block to block at 2000 A.
- **Switchgear Cell**: a 3 x 3 grid of slots for bus bars, neutral bars, lug blocks, 3-pole
  breakers, fuse sets, switch units and contactors; cells facing the same way are one lineup.
- **Panel Cover** for breaker panels and **Light Socket Cover** for conduit boxes.
- A 24 V control bus for the controls cabinet's digital outputs.

### Changed
- Default terminal colours follow the NEC: black, red, blue for the lines, white for the neutral,
  green for ground, the brown, orange, yellow set above 300 V.

### Fixed
- The flex conduit texture ran along the tube instead of around it.

## 0.37.1 and earlier

One feature per version, 2026-10-03 to 2026-10-10:

- 0.37.1 Disconnect (was Safety Switch); a placement crash.
- 0.37.0 PLC programs save, load, copy and paste.
- 0.36.0 Redstone Port.
- 0.35.0 Safety Switch; knockouts coloured by size.
- 0.34.0 Conduit colour bands, conduit boxes on ceiling tiles, quieter goggles.
- 0.33.0 PLC wires can be routed by hand.
- 0.32.x Drive ratings and 120 Hz, the motor's field weakening, typed device call arguments.
- 0.31.0 to 0.25.0 Controls cabinet: labels, colours and backlit buttons, up and down buttons and
  buzzer, control stations, radio remote and base, PLC throttle, hysteresis and smoothing, HMI
  panels and screens with gauges, the cabinet extension, analog modules.
- 0.24.0 to 0.19.0 Controls Cabinet with its DIN rail of modules, the block-diagram PLC with Lua
  blocks, the VFD control module and speed dial.
- 0.18.x Helm, flexible 1" conduit, Cat6 across physics bodies, the RF Connector box.
- 0.17.x Digital Voltage Regulator behaviour, the RF Connector, FE and stress rates.
- Earlier: FE Inverter, Load Bank, CT cabinet phase angle and frequency, synchroscope sync signal,
  cam-lock connector boxes, laser rangefinder, transformers, the inspector, conduit and Cat6.
