# PowerGrid: Modernized

An addon for [Create: Power Grid](https://github.com/patryk3211/PowerGrid) (NeoForge, Minecraft 1.21.1).
It carries the computer-facing devices that used to live as local patches inside the Power Grid source tree,
so Power Grid itself can be updated from upstream releases without merging.

A player-facing guide to everything in the mod, including the computer APIs, is in
[docs/USER_GUIDE.md](docs/USER_GUIDE.md); the controls cabinet's terminals, module by module, are in
[docs/CONTROLS_CABINET_PINOUT.md](docs/CONTROLS_CABINET_PINOUT.md).

## Contents

| Block | Purpose | CC: Tweaked | OpenComputers |
| --- | --- | --- | --- |
| Digital Voltage Regulator (2 kV and 8 kV) | Computer-controlled DC output | peripheral | network node |
| Analog I/O Module | Analog voltage in/out for computers | peripheral | network node |
| Clamp Meter | Reads current in any wire passing through its jaw | peripheral | network node |
| CT Cabinet | Four-channel power and energy meter, conduit-wired | peripheral | network node |
| Line Voltmeter | High-impedance voltage probe | peripheral | network node |
| Line Ammeter | Series shunt ammeter | peripheral | network node |
| Controls Cabinet | DIN rail of I/O, relay, VFD and PLC modules behind a door of buttons and lights; contactors, control and timer relays, overload relays and voltage monitors run on one rung each with no PLC | peripheral | network node |

## Breaker panels

Wall-mounted load centres in the style of a US residential panel, with plug-on breakers:

| Panel | Main / largest breaker | Lugs | Branch spaces |
| --- | --- | --- | --- |
| 200 A Breaker Panel | 200 A | 1 (Line, Neutral) | 8 |
| 400 A Breaker Panel | 400 A | 1 | 12 |
| 800 A Breaker Panel | 800 A | 1 | 12 |
| 200 A Split-Phase Breaker Panel | 200 A | 2 (L1, L2, Neutral) | 12 |
| 400 A Split-Phase Breaker Panel | 400 A | 2 | 12 |
| 400 A Three-Phase Breaker Panel | 400 A | 3 (L1, L2, L3, Neutral) | 12 |
| 800 A Three-Phase Breaker Panel | 800 A | 3 | 12 |

Breakers come in four frame sizes, 1-50, 51-200, 201-400 and 401-800 A, in one-, two- and
three-pole versions. The trip rating is set once the breaker is in: look at it with a wrench and
scroll, or click for the settings board. Any frame up to the panel's rating fits, and without a
main breaker the panel is dead. The main must have as many poles as the panel has lugs.

- Each row of spaces sits on the next lug down the panel, both columns of a row on the same lug,
  as in a real load centre. A two-pole breaker takes two poles' worth of rows in one column and
  lands each pole on the next lug (240 V across L1 and L2 on a split-phase panel); a three-pole
  takes three and all three phases. All poles switch and trip together under one handle. Bigger
  frames are bigger breakers: the 201-400 A frame takes two rows per pole and the 401-800 A frame
  three, the extra rows being dead. Multi-pole breakers are crafted from that many single-pole
  breakers of the same frame and an iron nugget.
- Wiring enters through conduit knockouts, four on top, four underneath and two on each side (see
  the conduit section). In the panel's splice editor the
  points are the line lugs (**Line**, or **L1..L3**), **Neutral** (a plain junction for every return)
  and **Circuit 1..N**, each fed from its lug through its breaker. Odd circuits sit in the left
  column, even in the right, top to bottom; a two-pole breaker in spaces 1 and 3 is "Circuit 1/3".
- Right-click a space with a breaker to plug it in (it starts OFF). Right-click a breaker with an
  empty hand to flip it; shift-right-click pulls it. A tripped breaker goes to OFF on the first click
  and ON on the next, like the real thing.
- Trip curve: instant at 8x the rating, about two seconds at 2x, five at 1.5x, half a minute at
  1.1x, never at or below the rating. Tripping sparks and plays the breaker sound.
- Goggles list every space with its rating, pole count, handle position and live current.
- With a breaker in hand every space it would fit is outlined on the panel and the one under the
  crosshair is drawn bright. A **Breaker Blank** fills an unused space. A **Breaker Lockout** on an
  installed breaker freezes its handle (it can still trip); shift-click the breaker to take the lock
  off. Right-click a space with a renamed name tag to label it; the label shows in goggles, messages
  and the splice editor. A plain name tag clears it.
- Splicing a live terminal, or cutting or pulling live wire out of conduit, shocks you. Damage grows
  with the voltage or current involved, and the death message says who forgot their lockout tagout.

**Panel Extension**: place one directly under a panel (or under its first extension) on the same
wall and the panel grows by its row count again on the same bus, up to two extensions for 36 spaces.
A breaker may span down into an extension, so a 9-row 3-pole 800 A fits. The extension has four
knockouts along its bottom and two down each side and covers the head's bottom ones; every click,
wire and wrench setting on it goes to the head panel. Taking an extension out drops the breakers in
it and any below it.

## Switchgear

For loads beyond what a panel carries, a **Switchgear Section** is a floor-standing cabinet with a
2000 A three-phase bus and one 3-pole breaker space in its door. Place sections side by side facing
the same way and their buses join (through hidden bus bars between the cabinets), so a row of
sections is one lineup on one bus; goggles show how many sections are in it. Each section has
eight knockouts, four on top and four underneath, and its splice points are the bus (L1, L2, L3, N)
and the breaker's load side (Load L1..L3). Land the feed on any section's bus, or on a section's
load side to make that section's breaker the main. Any 3-pole frame fits, and its rating is set
with a wrench like a panel breaker. The bus bars carry 2000 A and burn like any wire beyond it.

## Bus duct and custom switchgear

**Bus duct** moves L1, L2, L3 and a neutral from block to block at 2000 A without conduit: lay
segments and they join end to end by themselves (any segment whose axis points at a neighbour
joins it, so corners need no special piece), feed a run through a **Bus Duct End Feed** with four
lugs and two knockouts, and tap it anywhere with a **Bus Duct Plug-In Disconnect** that snaps onto
a face of the duct: three contacts and a neutral through to four load lugs, a handle, a lockout,
two knockouts. A duct dropped onto a switchgear section or a switchgear cell joins its bus.

**Custom switchgear** is built from **Switchgear Cells**: cabinets with a 3 x 3 grid of slots that
take copper bus bars, neutral bars, ground bars, lug blocks, any 3-pole breaker, fuse sets (100 to
800 A, scrap when blown), switch units, redstone-driven contactors, combination starters (breaker,
contactor and overload relay on one full-load-amps setting) and metering units (volts, amps and
watts per phase, for goggles and for computers: a cell is a `powergrid_gear_cell` peripheral and
component). Slots connect where both offer the same conductor across their shared edge, and the
edges of a cell join the next cell facing the same way through hidden bus bars, so a lineup of any
shape is wired by what sits next to what. Lug blocks are the splice points for the cell's ten
knockouts and take hanging wire; bars burn out past 2000 A. A **Bus Duct Plug-In Breaker** is the
plug-in disconnect with a wrench-set 3-pole breaker for a handle. See the user guide.

**Ground and GFCI.** Every breaker panel has a Ground point bonded to its neutral, so a fault from
a hot to a grounded load comes home through the panel, where goggles show it. A **1-50 A GFCI
Breaker** takes the circuit's neutral on its own point and trips on 50 mA out that does not come
back, as a real one does. A **Receptacle Cover** turns a conduit box into a socket for power
cords. The electrical inspector now checks the code as well as the license: an unbonded panel
ground or a switchgear lug block without a ground bar fails the visit. The PLC has a **PID** block.

**Rectifier and capacitor bank.** The **Rectifier** is a six-pulse diode bridge in a wall cabinet
(L1, L2, L3 in, DC + and DC - out, a wrench-set smoothing capacitor) built from Power Grid's own
diode and capacitor elements, so the AC side can feed anything that only takes direct current. The
**Capacitor Bank** is three capacitors in delta behind a handle, 10 to 5000 µF each: on the fork's
AC it supplies real reactive power, so a bank beside a motor load raises the power factor the CT
cabinet reads, and too much of it goes leading.

## Transformers

Fourteen nameplates, sized after Create: PowerPlantGrid, each one block whose model spills into the
cells around it (invisible filler blocks carry the collision there and break with the unit):

| Nameplate | Size |
| --- | --- |
| Pole 480 V / 240 V, 1 kV / 240 V, 10 kV / 240 V, 35 kV / 240 V | White cans, from under a block to a block and a half tall; stand them on the ground or hang them on a pole by placing against its side. HV bushings on the lid, LV studs on the front, all for hanging wire. |
| Pad 1 kV / 240 V, 10 kV / 240 V, 1 kV / 208 V, 10 kV / 208 V, 10 kV / 480 V | Grey tanks on a skid, 1.5 blocks wide and 1.75 tall, bushings on the lid: tall HV at the back, short LV at the front. |
| Substation 35 kV / 480 V, 35 kV / 10 kV, 100 kV / 35 kV | Two to two and a half blocks wide and two tall, radiators down both sides, bushings on the lid. |
| Dry-Type 480 V / 240 V, 480 V / 208 V | An indoor cabinet two blocks tall, wired through knockouts and spliced inside like a panel. |

- **Split-phase** nameplates (a 240 V low side) have H1, H2 and a centre-tapped X1, N, X2.
  **Three-phase** ones (a 208 or 480 V low side, line-to-line) are delta primary H1, H2, H3 and
  star secondary X1, X2, X3 with neutral X0, the standard distribution bank with its 30° shift.
- Two **tap** value boxes on the front, HV on the left and LV on the right, move each winding in
  2.5% steps up to 10% either way of its nameplate. There is no on-load tap changer: changing a tap
  on a live winding arcs and shocks you.
- Pole cans carry **fused cutouts** on their high-side bushings: sneak-click the can with an empty
  hand to pull them open, work the taps dead, and push them closed again.
- Pad 3.5 kV and 8 kV to 480 V and a 35 kV to 8 kV substation unit match the AC fork's generator
  voltages. Three-phase units need an alternating feed: on stock DC Power Grid a delta primary is a
  short, which is physics, not a bug.
- Units heat with their copper losses and have a thermal limit sized to their rating; a pole can's
  cutout fuses blow on sustained overload, and closing the cutouts by hand replaces them.
- Every unit carries a **network jack** low on its front: computers read the nameplate, taps, each
  leg's voltage and current, the temperature and the cutouts as `powergrid_transformer`.
- Three tiers of tap control. Tier 1, pole cans and dry-types: taps by hand, dead. Tier 2, pad
  units: a **Tap Changer Drive** bolted to the tank steps the HV tap towards a target, one step per
  turn of its shaft, but only dead; live, it arcs and stalls. Tier 3, substation units: an on-load
  changer, the same drive moves the tap live, one step every two seconds. The target is set on the
  drive's value box or by a computer through the jack.
- Goggles show the taps, the rating and each leg's voltage and current. Feed either side; the other
  follows the ratio. On stock Power Grid these pass DC exactly as Power Grid's own transformer does.

## Conduit and conduit boxes

Conduit is laid empty, like Power Grid block wire, and wire is pulled through it afterwards. Nine
EMT trade sizes, 1/2" to 4", filled by the book (NEC Chapter 9): the pulled conductors' total
cross-section may take 53% of the raceway with one wire, 31% with two and 40% with three or more.
Every run also has numbered slots (4, 8 or 12) that cap the count of small wire in big pipe. How
many conductors of one gauge each size takes:

| Conduit | Area (sq in) | Slots | 12 AWG | 8 AWG | 4 AWG | 1/0 | 4/0 | 500 kcmil |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 1/2" | 0.304 | 12 | 9 | 3 | 1 | 0 | 0 | 0 |
| 3/4" | 0.533 | 12 | 12 | 5 | 2 | 1 | 0 | 0 |
| 1" | 0.864 | 12 | 12 | 9 | 4 | 1 | 1 | 0 |
| 1-1/4" | 1.496 | 12 | 12 | 12 | 7 | 3 | 1 | 1 |
| 1-1/2" | 2.036 | 12 | 12 | 12 | 9 | 4 | 1 | 1 |
| 2" | 3.356 | 12 | 12 | 12 | 12 | 7 | 4 | 1 |
| 2-1/2" | 5.858 | 12 | 12 | 12 | 12 | 12 | 7 | 3 |
| 3" | 8.846 | 12 | 12 | 12 | 12 | 12 | 10 | 5 |
| 4" | 14.753 | 12 | 12 | 12 | 12 | 12 | 12 | 8 |

**THHN building wire** comes in 14, 12, 10, 8, 6, 4 and 2 AWG, 1/0, 2/0 and 4/0, and 250, 350 and
500 kcmil, each an ordinary Power Grid wire item with the real conductor area, 75 °C ampacity and
resistance, crafted from copper and dried kelp. Other wires (Power Grid's own, or another addon's)
count as the smallest gauge whose ampacity covers their rated current, so Power Grid's 80 A copper
wire fills a conduit like 4 AWG.

The **Conduit Box** is an 8 x 8 px wall box with three hubs on each of its four edges. It is
placed open; a **Blank Cover Plate** closes it as a plain pull box where runs cross and join, and a
**Node Cover Plate** closes it with twelve colour-coded terminals for ordinary wires. Shift-click
a box with an empty hand to take its plate off. Hold a conduit item, click a hub, click along the
walls, floors or ceilings the run should follow (the route is previewed as you go), and finish on
a hub of another box or a panel knockout. Sneaking with wire cutters takes a whole run up again. A
run cannot tee; give it a box. One run per hub.

**Pulling wire**: right-click a closed run with any Power Grid wire item, from this mod, Power Grid
or another addon. One conductor of that wire goes through, consuming the wire's usual items per
metre, and keeps that wire's resistance and ampacity. A wire that would overfill the run is refused
with the fill it would reach. Pulled wires are invisible inside the tube and are numbered and
coloured in pull order (black, white, red, blue, orange, brown, ...), so a two-wire pull is a black hot
and a white neutral; right-click a wire's pin in the splice editor to give it any of the twelve colours.
A run takes dye like any Power Grid wire. Wire cutters pull the last wire
back out; an empty hand or a multimeter on the run lists the fill and every slot with its wire,
gauge and current, and the splice editor names the wire under each pin; taking the conduit up drops
all of them. A wire that is overloaded burns out like any Power Grid wire and frees its slot.

Right-click a box to open the splice editor. The first row is the cover terminals (only under a
node plate), every hub with a run is a row of that run's slots, filled where a wire is pulled. Click two pins to splice them, click
the pair again to undo, or click a hub's label to land all of its pulled wires on the cover terminals
of the same number. So a box at the end of a run exposes the wires on its cover, and a box in the
middle joins runs.

The **Conduit Socket** is the equipment end of a run: a 6 x 6 px fitting with one knockout and a
cord socket, placed like Power Grid's socket: wrench its face to turn the knockout. The first two wires pulled through its run land on the socket's two poles by
themselves, and a Power Grid copper cord plugs into it with one click, then splits onto the
machine as usual. A cord's split end can also land directly on two cover terminals of a Conduit Box.
**Gang Boxes** of one to four gangs take device items, single-pole, 3-way and 4-way switches, push buttons, receptacles and blanks, all wired from the splice screen. The older single-device fittings remain:
The **Conduit Switch** is the same fitting with a toggle instead of a socket: the first two wires
pulled through its run land on Line and Load, and an empty-hand click joins or parts them.

Each fitting takes conduit up to a trade size: 1-1/2" at a Conduit Box or a device knockout, 1" at a
socket or switch, 2" at a breaker panel, anything at switchgear and at the **Pull Box**, a full-block
cabinet with two knockouts on each face but the door and no terminals, spliced inside like a blank box.
Put a pull box directly under or over a panel on the same wall and the two join through a 4" **gutter
nipple** by themselves: a short run the box lays, that wire is pulled through like any other, so the
feeders come up the gutter and into the panel without a conduit small enough to fit a knockout.
The **Terminal Cabinet** is the same cabinet with twelve lugs on its door, the meeting point of big wire
and big conduit: hang 500 kcmil on a lug, splice it to a conductor in a 4" run inside.
Sockets and switches carry two knockouts, one on each edge, so a switch sits in line on a run with the
neutral passing through; sneak-click a switch, or click a socket with no cord, for their splice editor.

The Digital Voltage Regulator, Analog I/O Module, Line Voltmeter and Line Ammeter each carry two
knockouts as well as their ordinary terminals. Land conduit on a knockout, pull wire, then click the
device body with an empty hand to open its splice editor, where the points are the device's own
terminals. Ordinary wires on the terminals keep working alongside.

Breaker panels are wired the same way: they have no exposed terminals, only four knockouts along the
top and four along the bottom. Right-click the panel front outside the breaker spaces to open its
splice editor, where the points are Line, Neutral and every circuit.

When OpenComputers is present the mod also registers a block driver that exposes Power Grid's own gauges,
energy meter and batteries as read-only OpenComputers components.

## Cat6 cable and network jacks

The Network Switch has two modes, cycled by sneak-clicking it with an empty hand: **switch** mode
joins every port into one network (components cross, like one long cable), **relay** mode gives each
port its own network and only passes network messages between them, hop counted, like the
OpenComputers relay. Conduit and Cat6 refuse Power Grid's own connectors and nodes: they only land on
knockouts and jacks.

The **Cat6 Cable** is a Power Grid hanging wire that carries computer network traffic instead of current.
It renders and sags like any other wire, is placed with two clicks, and is picked up or cut the same way,
but it only connects **network jacks**:

- The regulators, Analog I/O Module, Line Voltmeter and Line Ammeter have a jack built in (the cyan terminal).
  Ordinary wires refuse that terminal and the Cat6 refuses the electrical ones.
- The **Network Jack** block is a small wall plate for the computer end. Adjacent ComputerCraft wired
  modems and cables (and OpenComputers cables) join its network, so a computer plugs in through a
  wired modem next to a jack exactly as it would with stock cable.
- The **Network Switch** has eight numbered ports and behaves like the jack otherwise: one network
  node, adjacent modems and cables join it. On a floor it faces you; on a wall it mounts as a vertical
  plate with the ports facing out; on a ceiling it hangs. Click nearest the port you want; a port
  lights up while a cable is plugged into it.

Every port takes exactly one cable, so fanning out from a device means going through a switch. The
cable item shows a live preview of the pending connection: green when it can be made, red when not.

On ComputerCraft each jack is a node in the wired network and a device jack publishes the device's
peripheral, named `<block>_<x>_<y>_<z>` (negative coordinates are prefixed with `n`), so
`peripheral.find("vfd")` or `peripheral.wrap("vfd_12_64_n5")` works from any computer on the run.
On OpenComputers the cable links the two jacks' nodes into one network. One cable carries both.

Placement works like Power Grid wires: click a jack, then click the second jack to hang the cable, or
click plain blocks in between to lay it along their surfaces and finish on the second jack. Click a
free end of a laid run with the cable to continue it, shift-right-click in the air to cancel. Runs
cannot branch; wire cutters pick up a whole run.

Cables re-link themselves once a second, so jacks that unload and reload, or a rebuilt network, recover
without any manual action. Breaking a jack drops a hanging cable and trims the last segment of a laid run.

## Radio links and metering

Cat6 across the air. A **Radio** (line, neutral, Cat6 jack, coax port) becomes whatever the antenna
on its **Coax Cable** makes it: a **Dish Antenna** is one end of a point-to-point link with a one
degree beam, a **Sector Antenna** is a base station with an aimed beam 30 to 180 degrees wide, an
**Omni Antenna** is a client that roams between the sectors of its carrier. Links pair by typed link
ID rather than channel, reach 2000 blocks for dishes, 1000 for a 120° sector (more the narrower its beam) and 500 for omnis (config), lose reach with the length of the coax run, bridge or relay the networks they join, carry a **Cell Card** in any OpenComputers card slot or on a CC: Tweaked pocket computer as a roaming client, and
join the two radios' jacks exactly as a cable would, so OpenComputers and CC: Tweaked networks merge
across them. Antennas are aimed to a tenth of a degree on a sneak-click screen, with goggles reading
the bearing to the partner and the degrees off axis. A **Cable Hanger** carries eight coax or Cat6
lines through pass-through clips on one bracket. Antennas on Sable bodies keep their links.

Metering on top: a **Meter Antenna** on a CT cabinet files the cabinet's readings every ten seconds
under a meter ID and a utility, and a **Meter Collector** hears every meter of its utility within
2000 blocks and hands the last reports, with their age, to the computers on its jack as
`powergrid_collector`, raising `meter_report` as they come in. Store and forward, no billing in the
mod: that is a Lua program's job.

## AC support (one jar)

There is one jar. It runs on the stock Power Grid release, which simulates direct current only, and
on [powergrid-ac](https://github.com/DaRealML/powergrid-ac), an experimental fork that replaces the
Power Grid jar and adds alternating current: alternators with pole pairs, three-phase machines,
reactive components and sub-tick solving. The mod detects the fork at startup (the log line says
which it found) and, with it:

- Every meter reads the RMS of the last tick instead of one instantaneous sample: breaker trip
  curves, the line ammeter and voltmeter, the clamp meter, the analog inputs and the regulator
  readouts.
- The CT cabinet meters real power with the fork's wattmeter element and reports a power factor per
  channel: `getPowerFactor(channel)` on the peripheral and the component, `powerFactor` in
  `getReadings()`.
- The Digital Voltage Regulator holds its output RMS voltage at the setpoint, so on an alternating
  feed it behaves as a variable transformer.
- The split-phase and three-phase transformers carry the phases (a delta-star bank shifts 30°), and
  their goggle readings are RMS.
- **Three-Phase Pump** and **Pump Stage** appear: Power Grid's pump on three windings, steady on AC,
  reversed by the phase sequence, and reaching further with every stage bolted onto its sides (each
  stage draws the pump's power again and adds its range again, for the same flow).
- **Three-Phase Motor** and **Three-Phase Drive** appear. The motor is a Create generator with U, V,
  W terminals: its speed is the synchronous speed for its pole-pair setting (value box on the
  terminal box) at the supply frequency, less a little slip under load, in the direction the phase
  sequence dictates. The drive takes three-phase (or DC) in on L1, L2, L3 and puts out three phases
  at the frequency on its value box or a computer command (`powergrid_three_phase_drive`), holding
  the rated volts per hertz, ramping at a set rate, reversible; the real power it delivers is drawn
  from its input.
- On a direct-current network every reading is the same number stock Power Grid gives.

Without the fork the four AC blocks are not registered (their recipes and loot are skipped) and
every meter reads the instantaneous value, exactly as before. Swapping between the two Power Grid
jars on an existing world keeps everything but the AC blocks.

Building: the mod compiles against the fork jar (`powergrid_jar` in `gradle.properties`, a superset
of stock on every class the mod uses); everything outside the `ac` package also compiles against
stock, which CI checks with `./gradlew compileJava -PstockCompat=true -Ppowergrid_jar=<stock jar>`.
The AC-only code lives under `com.nolanbaker.pgmodernized.ac` and is reached only through
`fork/ForkHooks`, which loads it reflectively when the fork is present.

- **Synchroscope**: a wall meter with Bus and Incoming potential inputs (each a line and its
  neutral). The needle shows the angle the incoming leads the bus and turns at the slip; the face
  goes green when slip, angle and voltage are within a tenth of a hertz, ten degrees and five
  percent. Goggles read it out; computers see it as `powergrid_synchroscope`.
- **Creative AC Source**: L1, L2, L3 and a neutral at a chosen line-to-neutral voltage and
  frequency, unlimited current; sneak-click for split-phase.

## Cable chain

Wires onto Create Aeronautics bodies. A **Cable Chain Anchor** is a small pull box: a 4" conduit
knockout, a chain post, four studs (L1, L2, L3, N) and a network jack. Put one on the gantry and
one on the trolley, then click them in turn with **Cable Chain** items. A 4" raceway now hangs
between the chain posts: pull wire through it like any conduit run, and splice it to the conduit
or the studs in each anchor's editor. It always carries a Cat6 pair between the two jacks. Because
the trolley is a Sable body, the chain re-projects that end into world space every few ticks and
re-lays itself toward it, so it is drawn and clicked where it hangs; the pulled conductors stay
connected through it. One item is two metres; the run is cut two items longer than the distance
at placement, so string it with the trolley at the far end of its travel. Click the chain with more links to lengthen it. Pull further than it reaches and it
snaps, dropping links and pulled wire. Longest run is a config value (32 m by default).

## Conductor rail

The other way onto a moving body: an insulated conductor rail along the runway and a collector on
the trolley, as on a real overhead crane. **Conductor Rail** blocks (four bars on a bracket, any
mounting face) are laid end to end; a **Rail Feed Box** anywhere in the run makes it live. The feed
is a pull box whose studs L1, L2, L3 and N are the bars, with a 4" knockout and a Cat6 jack that
becomes the run's data channel. The **Rail Collector** is the same box on the body with a spring
arm and shoes out of its front: put it within three blocks of the rail in any straight direction; the arm swings to the rail it finds. Every half
second it projects its shoes into world space; while they sit in a rail block of a fed run, its
studs are the bars and its jack is on the data channel, through hidden Power Grid hanging wires that
follow the body. Leave the rail and the contact drops; come back and it is made again. Any number
of collectors can ride one run.

## Real life components

- **The electrical inspector.** Wire long enough and a villager in a hard hat and hi-vis turns up,
  walks to what you were working on, looks it over with a "Hmmmm", and asks for your **Electrical
  License**. Drop the card on the ground for him (or right-click him with it): he picks it up, reads
  it and tosses it back. Produce nothing and he stabs you, unless you right-click him with eight
  emeralds first. On average he visits once per ten minutes of electrical work, never twice within
  ten minutes, and he is never sent after creative players; but an inspector already about asks
  anyone, creative included, who does electrical work near him. Odds, cooldown, bribe and range are
  in `config/powergrid_modernized-common.toml`.
- **Electrical License.** Not craftable. Every newly generated village has an **Electrical
  Training Center** (a stone-brick school with a lightning rod on the roof) a few blocks east of
  its well or meeting point, and may have more among its houses; the chest holds one license along
  with wire and books. Villages that existed before the mod was installed have none. To check the
  building loads: `/place template powergrid_modernized:village/training_center`.
- **Copper scrap.** Pulling wire into conduit or editing a splice has a one-in-eight chance of
  leaving a piece of copper scrap in your pocket. Village toolsmiths, armorers and weaponsmiths buy
  eight scrap for an emerald, which is handy when the inspector comes round.
- **The push broom.** A hostile broom that spawns at night in the overworld, hops after you and
  sweeps you to death. Drops sticks, and sometimes the copper it swept up.

## Building

1. Drop a Power Grid NeoForge release jar into `libs/` and point `powergrid_jar` in `gradle.properties` at it.
   GitHub Actions does the same from the repository variables `POWERGRID_JAR_URL` (main) and
   `POWERGRID_AC_JAR_URL` (ac) and publishes the jar as a workflow artifact on every push.
2. Run `./gradlew build`. The mod jar lands in `build/libs/`.
3. Run `./gradlew test` for the circuit-simulation unit tests.

Only Power Grid's public API is used: the `ElectricBlockEntity` family, the `ResistanceValues` and
`ThermalValues` provider hooks, and public fields on the wire entities. No upstream classes are patched.

## Downloads

Every version is on the [Releases page](https://github.com/nolanbaker421/PowerGrid-Modernized/releases): the jar
and that version's changelog entry, published by the build the moment `mod_version` changes on `main`.

## Changelog

Every release is listed in [CHANGELOG.md](CHANGELOG.md), newest first.

## Notes for maintainers

- Blockstates, models, loot tables, recipes and tags are hand-shipped JSON under `src/main/resources`,
  copied from the datagen output the blocks had upstream. Registrate's datagen hooks are deliberately no-ops.
- Resistances and thermal limits are in `ModValues`; Power Grid's config transforms reject foreign blocks.
- Breaker panel models, textures, blockstates, loot tables and recipes are generated by
  `tools/gen_breaker_panel_assets.py`; its geometry constants mirror `PanelLayout.java`.
  `tools/gen_conduit_assets.py` does the same for the conduit box and mirrors `ConduitBoxGeometry.java`.
- A conduit run is `ConduitRunEntity` (a `BlockWireEntity` without current); pulled wires are
  `ConductorEntity` (hidden `BlockWireEntity`s made of the pulled wire item) that follow the run's path
  and die with it. Splice hosts (box, panel) share `conduit/splice/SpliceSupport` and `SpliceScreen`.
- `docs/legacy-inline-changes.patch` is the exact diff the blocks had against upstream Power Grid before the split.
- Lang keys used by the device GUIs still use the `powergrid.` prefix because the code goes through
  Power Grid's `Lang` helper, which hardcodes that namespace.

## Credits

- **Luna-Terra**: conduit box models and textures (the open box, blank, node and light covers).
