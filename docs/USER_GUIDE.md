# PowerGrid: Modernized — User Guide

An addon for **Create: Power Grid** that adds US-style electrical hardware (breaker panels, conduit,
junction boxes), computer-controlled devices, and a thin network cable for ComputerCraft and
OpenComputers. This guide covers everything in the mod. It assumes you already know the basics of
Power Grid: wires land on terminals, every wire is a single conductor, goggles show readings.

---

## 1. Installing

You need, on Minecraft 1.21.1 with NeoForge:

| Mod | Version |
| --- | --- |
| Create | 6.0.9 or newer |
| Create: Power Grid | 0.6.2 or newer (the normal release, unmodified) |
| PowerGrid: Modernized | this jar |

Optional, picked up automatically if present: **CC: Tweaked** (peripherals) and **OpenComputers**
(components). Nothing in the addon changes Power Grid itself; it is a plain addon jar.

**The AC fork.** DaRealML's powergrid-ac is a replacement for the Power Grid jar, not an addon.
This mod is one jar for both: with stock Power Grid every meter reads instantaneous values; with
the fork installed the mod notices at startup, meters read RMS and real power, and the three-phase
blocks (motor, drive, pump and pump stage, synchroscope, creative AC source, FE inverter, load bank,
RF connector) appear in the creative tab. Swapping Power Grid jars on an existing world keeps
everything except those blocks.

Everything is in its own creative tab, "PowerGrid: Modernized". All blocks are mined with a pickaxe.

---

### The AC build

Power Grid itself is direct current. If you run the experimental
[powergrid-ac](https://github.com/DaRealML/powergrid-ac) fork instead (alternators, three-phase,
transformer banks), use the AC build of this addon, `powergrid-modernized-ac-mc1.21.1-<version>.jar` (not the plain
`powergrid-modernized-mc1.21.1-<version>.jar`, which is the stock build and asks for Power Grid 0.6.2),
with `powergrid-mc1.21.1-0.6.1-ac.7.jar` or newer in place of the regular Power Grid jar. The AC
build will not start on the regular jar, and says so.

On the AC build every meter, breaker and analog input reads RMS, the figure a real instrument
shows, and the CT cabinet meters real power and a power factor per channel. Currents and voltages
that alternate symmetrically read positive; direct or rectified ones keep their sign. The VFD holds
its output at the RMS setpoint. On a direct-current circuit nothing reads differently from the
regular build.

## 2. What is in the box

| Item | What it is |
| --- | --- |
| Breaker Panel 200 A / 400 A / 800 A | Wall-mounted load centres with plug-on breakers |
| Breakers 1-50, 51-200, 201-400, 401-800 A | Plug-on breaker frames; the trip rating is set with a wrench once installed |
| Breaker Blank | Filler plate for an unused space |
| Breaker Lockout | Hasp that freezes a breaker handle |
| 1-50 A GFCI Breaker, 2-Pole, 3-Pole | Breakers whose load neutral lands on them; trip when 50 mA goes out on the poles and does not come back |
| Rectifier | Six-pulse diode bridge: three-phase (or single-phase) AC in, smoothed DC out |
| Capacitor Bank | Three capacitors in delta on a handle, for power factor correction |
| Three-Phase Pump, Pump Stage | Power Grid's pump on a three-phase motor; stages bolt on for more reach (AC build) |
| Radio, Dish / Sector / Omni Antenna, Coax Cable, Cable Hanger | Cat6 across the air: point-to-point dishes and carrier networks of sectors and cells, aimed to a tenth of a degree |
| Meter Antenna, Meter Collector | Smart metering: CT cabinets report to a head end 2000 blocks away |
| Conduit 1/2", 3/4", 1" | Empty raceway, laid along surfaces, that wire is pulled through |
| Conduit Box | Small wall box: ends and splices conduit runs; takes a blank, node, light socket or receptacle cover plate |
| Conduit Socket | Tiny fitting that turns the end of a conduit into a cord socket |
| Conduit Terminal Block | The same fitting as a device connector: a run ends here and feeds the block the box is mounted on |
| Blank, Node, Light Socket, Receptacle Cover | Cover plates for a conduit box: closed, twelve terminals, a lamp, a cord socket |
| Panel Cover | A door for any breaker panel |
| Switchgear Cell | Cabinet with a 3 x 3 grid of slots for bus bars, neutral and ground bars, lug blocks, breakers, fuse sets, switch units, contactors, combination starters and metering units |
| Bus Duct, End Feed, Plug-In Disconnect, Plug-In Breaker | Three phases and a neutral from block to block at 2000 A, with the boxes that feed and tap it |
| Digital Voltage Regulator (2 kV, 8 kV) | Computer-controlled voltage/current source |
| Analog I/O Module | Four analog outputs and four analog inputs for computers |
| CT Cabinet | Four-channel power meter: volts, amps, watts and energy per feeder |
| Clamp Meter | Reads the current in any wire passing through its jaw |
| Line Voltmeter | High-impedance two-probe voltmeter |
| Line Ammeter | In-line shunt ammeter |
| Cat6 Cable, Network Jack, Network Switch | Thin computer network cabling |

---

## 3. Conduit

Conduit is laid like Power Grid block wire and is empty when placed. You pull real wire through it
afterwards, so it works with any Power Grid wire, including wires from other addons, and each pulled
wire keeps its own gauge (resistance and ampacity). Nine EMT trade sizes:

| Conduit | Knockout colour | Area (sq in) | Slots | Tube |
| --- | --- | --- | --- | --- |
| 1/2" | white | 0.304 | 12 | 1.5 px |
| 3/4" | yellow | 0.533 | 12 | 2 px |
| 1" | red | 0.864 | 12 | 2.5 px |
| 1-1/4" | blue | 1.496 | 12 | 3 px |
| 1-1/2" | green | 2.036 | 12 | 3.5 px |
| 2" | orange | 3.356 | 12 | 4 px |
| 2-1/2" | purple | 5.858 | 12 | 5 px |
| 3" | brown | 8.846 | 12 | 5.5 px |
| 4" | black | 14.753 | 12 | 6.5 px |

The tube itself is plain steel in every size. The **knockouts** are painted: each fitting's
knockouts wear the colour of the largest size they take, so a 4" run is never offered to a
green knockout. Red is 1" (socket, switch, controls cabinet), green 1-1/2" (conduit box and most
devices), orange 2" (disconnect), black 4" (breaker panel, switchgear, pull box, cam-lock box,
rail and chain boxes, load bank, FE inverter). Goggles say the same in words.

### Laying a run

1. Place a fitting at each end: a **Conduit Box**, a **Conduit Socket**, a breaker panel knockout,
   or a knockout on one of the devices (section 6).
2. Hold the conduit item and click a **hub** (the small knockout nub on a fitting).
3. Click the walls, floors or ceilings the run should follow. It hugs surfaces and turns corners.
4. Finish by clicking a hub on the other fitting.

Two knockouts within a metre of each other get one straight piece between them, an offset nipple,
however they are offset; no routing, no stubs. Bending it with the bender turns it back into a
routed run.

While a run is pending, a click on any block, including a panel, a device or another box, routes
the run across its surface; only landing needs a hub. The preview draws the route the run will
take, knockout stubs included. A short sideways jog in a run, such as between two knockouts a
pixel or two apart, draws as one smooth offset rather than two elbows.

One run per hub. A run cannot tee; if you need a branch, put a box there. Every fitting has a largest
size it takes: a Conduit Box and the device knockouts stop at 1-1/2", a socket or switch at 1", a
disconnect at 2"; breaker panels, switchgear and the Pull Box take anything up to 4". To continue an open run,
click its free end with conduit. The route is previewed in green (or red where it cannot go) while
a run is pending. Shift-right-click in the air cancels a pending run. Sneak and right-click a run
with wire cutters to take the whole run back up; it drops any wire inside it.

### Pulling wire

The splice editor draws the box as a schematic. Knockouts with runs stand in two columns, left and
right, where they are on the box, with a pin per pulled conductor. Between them the box's own
terminals are laid out the way it is built: a breaker panel shows its main, its two columns of
breakers with a lug pin on the outer edge of each space, a neutral bar on the left and a ground
bar on the right with a landing slot per wire; a controls cabinet shows its supply and its rail,
one box per module with the channel pins on the sides; everything else is a plain column. Wires
run through a duct down each side and a gutter above and below, each in its own lane, so nothing
crosses that does not have to. Click a pin, then another, to splice; click a knockout's name to
land its wires by number; right-click a wire to recolour it, shift and right-click to label it,
where the twelve wire colours sit under the label field to pick one outright.
The window scrolls when a panel is taller than the screen.

Right-click a **closed** run (a hub on both ends) with any Power Grid wire item. One conductor of that
wire goes through, consuming that wire's usual items per metre. Repeat with the same or a different
wire until the conduit is full. Pulled wires are numbered and coloured in US order:

1 black, 2 white, 3 red, 4 blue, 5 orange, 6 brown, 7 yellow, 8 purple, 9 pink, 10 tan, 11 gray, 12 green.

So a two-wire pull is a black hot and a white neutral, and a three-phase pull with neutral is black,
white, red, blue. If a run needs another neutral, or you keep your own colour code, **right-click a
wire's pin in the splice editor** to step it through the twelve colours; the colour follows the wire
everywhere it is named. A run itself takes dye like any Power Grid wire, so conduit can be painted.
No dye is the bare galvanized grey, so to strip the paint, **right-click the run with sand**: it
sandblasts the run back to bare steel and uses one sand.

Hardware lugs wear the same code, so a wire lands on a lug of its own colour: **L1 black, L2 red,
L3 blue, neutral white, ground green** on panels, switchgear, disconnects, cam-lock boxes, rail
feeds, cable chains, motors and drives, and a single-pole switch is black on its line and red on its
load. A transformer colours each winding by its nameplate: black, red, blue with a white neutral at
120/208/240 V, and **brown, orange, yellow with a gray neutral** at 277/480 V, the usual second set
where two voltage systems share a building (NEC 210.5(C)). The NEC gives no colour above 600 V, so
medium-voltage bushings borrow that higher set. Only white or gray for the grounded conductor (200.6)
and green for ground (250.119) are actually required; the line colours are trade practice.

**Conduit fill** is figured by the book (NEC Chapter 9, Table 1): the pulled conductors' total
cross-section may take 53% of the conduit's internal area with one wire in it, 31% with two, and
40% with three or more. A wire that would go past that is refused, and the message tells you the
fill it would have reached. Every run also has numbered slots (4 in 1/2", 8 in 3/4", 12 above)
that cap the count whatever the gauge. Conductors of one gauge per run:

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

**THHN building wire** is this mod's wire, in thirteen gauges from 14 AWG to 500 kcmil. Each is an
ordinary Power Grid wire item (it hangs between terminals like any other) with the real conductor
area, ampacity at 75 °C (the current it burns out above) and resistance per metre; hover the item to
see them. Recipes are shapeless: dried kelp with copper nuggets (14 to 10 AWG), copper ingots
(8 AWG to 4/0) or copper blocks (250 kcmil and up), eight metres a craft. Power Grid's own wires and
another addon's count for fill as the smallest gauge whose ampacity covers their rated current, so
Power Grid's 80 A copper wire takes the room of 4 AWG and its 160 A iron wire that of 2/0.

- Right-click the run with **wire cutters** to pull the last wire back out (you get it back).
- Right-click the run with an **empty hand** or the **multimeter** to see the fill and every slot:
  colour, wire, gauge and current.
- A wire driven past its ampacity burns out like any Power Grid wire and frees its slot.

### Conduit Box

An 8 x 8 pixel wall box with **three hubs on each of its four edges** (twelve runs). It is placed
open, and takes a cover plate:

- **Blank Cover Plate**: a closed pull box. Runs land on it and are spliced to each other inside;
  nothing is exposed. This is the fitting for turning corners and joining runs.
- **Rotary Isolator Cover** and **Rotary Changeover Cover**: a red knob on a yellow plate on the
  box, four poles like the enclosures. The isolator has eight screws, **Line L1, L2, L3, N** down
  the viewer's left and **Load L1, L2, L3, N** down the right, OFF or ON; the changeover twelve,
  **Source 1** down the left, **Source 2** down the right and **Load** along the bottom, 1 - OFF -
  2. A bare hand on the knob turns it a position; the rest of the plate opens the editor as usual.
  Goggles show the position. The enclosures are under *Rotary isolation switches*.
- **Light Socket Cover**: closes the box with a lamp holder on it. The editor offers **Lamp
  line** and **Lamp neutral**; splice a hot and a neutral to them and the 60 W lamp lights the
  room from ten watts up (goggles read its power). Crafted from a blank plate, a copper nugget
  and a glass pane. Works on a ceiling tile box too.
- **Receptacle Cover**: closes the box with a receptacle on it. The editor offers **Receptacle
  line** and **Receptacle neutral**; splice a hot and a neutral to them and Power Grid's power
  cords plug into the face, exactly as on a Conduit Socket, and come out again with an empty
  hand. Crafted from a blank plate and two copper nuggets.
- **Node Cover Plate**: closes the box with **twelve colour-coded terminals** on the cover that
  ordinary wires land on, and that the splice editor offers as points.

Right-click an open box with a plate to fit it; shift-right-click the box with an empty hand to
take the plate off (a node plate will not come off while wires hang on its terminals, nor a
receptacle cover with a cord in it).

Right-click the box with an empty hand to open the **splice editor**:

- The first row is the twelve cover terminals, when there is a node plate.
- Every hub that has a run is a row of that run's slots. Filled pins are pulled wires; hollow pins
  are empty slots.
- Click a pin, then another pin, to splice them. Click the same pair again to remove the splice.
- Click a hub's **label** to land every pulled wire of that run on the cover terminal of the same
  number in one go.
- Selecting or hovering a pin lights up everything it is electrically joined to.
- Hover a pin to see the wire type in it.

A splice is a near-zero-ohm connection. A conductor spliced to two others makes a three-way group.
Splices to a wire that is pulled out go away by themselves.

Goggles on a box show how many runs land on it and a splice count; sneak to list every run with
its size and fill. Open the editor to see the splices.

**On a ceiling tile.** Right-click the top of a Power Grid Ceiling Tile with a conduit box and
the box sits on top of the tile, in the plenum above the ceiling, the way a tile takes a Wire
Connector or a Cord Junction. It is the same box: twelve hubs, cover plates, the splice editor.
Runs leave its knockouts sideways, a pixel and a half over the tiles, and cross the tiles from
box to box without a wall in sight. A wrench takes the box (and its plate) off and leaves the
tile; breaking it drops both. Right-click the tile's underside from the room below instead and
the box mounts up into the tile in the room, as on a wall, for a light, a detector or a
receptacle under the ceiling.

**Pull stations.** A bare hand on the handle pulls the station; anywhere else on it opens the
splice editor, so a station is wired like any other cover or gang device. A wrench resets it.

**Monitor module.** A gang device with four points. **Loop +** and **Loop -** go across the
panel's initiating loop like a pull station's, and the panel lists it as a device. **Contact A**
and **Contact B** are its own sense circuit, five volts through a kilohm, watching for current:
splice any dry contact across them, a switch's Line and Load in the same box, a push button, a
relay's contacts over a run, a flow or tamper switch, or a plain jumper to test it. Anything
under a few thousand ohms counts as closed; put nothing live on those two points. A wrench
toggles it between **N.O.**, the default, which trips when the contact closes, and **N.C.**,
which trips when it opens, so an N.C. module with nothing across A and B sits tripped. A trip
closes a kilohm across the loop and the panel latches alarm until Reset; goggles on the box
show the module normal or tripped.

**Detectors in a gang box.** The **Smoke Detector** and **Heat Detector** gang devices are the
detector covers' equals for a gang box, on a wall, a ceiling, or set into either: a white puck
with a status light, green blinking at rest and red in alarm, on the initiating loop through its
Loop + and Loop - points like a pull station. The smoke detector trips at fire or lava within
four blocks, a lit campfire or anything burning; the heat detector only at fire in the next
block over. Either holds ten seconds past the last fire it saw, then clears itself. With
**Advanced Chimneys** installed, a smoke detector, cover or gang device, also trips on that
mod's smoke pouring out below it: a furnace, stove or fire with no chimney, or a chimney ending
indoors, within six blocks sideways and sixteen down, with nothing solid between the outlet and
the detector's height, as smoke rises and collects under the ceiling. A fire on the floor of a
tall hall reaches the detector on its ceiling. The panel
addresses, names and lists them as it does any detector.

**Annunciator.** The three-gang **Fire Annunciator** mirrors its panel: the same lights and
display, and its screen shows the panel's state, every device with its status and zone, and
every zone with its count and whether it is in alarm. It is an operator's station, not a
programmer's: **Drill** sounds the alarm with no device in alarm, **Silence** quiets the horns,
**Reset** clears; zones are assigned and named at the panel itself, where the same screen has
the arrows, Remove and Zone name as well.

**Computers and the PLC.** Over its Cat6 jack the panel is the ComputerCraft peripheral and
OpenComputers component `powergrid_fire_alarm` (see *Computer integration*): its state, every
device and zone, Silence, Reset and Drill, and events as they change. A PLC on the same network
reads the tags `FA` or `FA.ALARM`, `FA.TROUBLE`, `FA.SILENCED`, `FA.POWER`, `FA.DRILL`, `FA.Zn`
for zone n and `FA.n` for the device at address n, and writes `FA.SILENCE`, `FA.RESET` and
`FA.DRILL`. Both work the one panel; neither gets in the other's way.

### Conduit Socket

A 6 x 6 pixel fitting for the equipment end of a run. It has one hub and a **cord socket**: the first
two wires pulled through its run land on the socket's two poles automatically, and a Power Grid
copper cord plugs into it with one click, then splits onto the machine as usual. Click the socket
with an empty hand to unplug the cord, or, with no cord in it, to open the splice editor for its two
knockouts. Place it with the clicked face as its back; wrench its face to
turn the hub to any of the four directions. There is nothing to splice.

### Conduit Terminal Block

The Conduit Socket's box with a **two-pin port** on its face instead of a cord socket: Power
Grid's Device Connector for the end of a run. Mount it on the device to feed, run conduit into the
knockout and pull wire through: the first two wires land on its line and neutral by themselves, in
that order, and what they carry goes out the back into the block the box sits on. A Power Grid
device that takes a connector (a battery, heater, factory light, pump, electromagnet, contactor,
generator winding, solar panel) is joined to line and neutral by hidden bus bars, exactly as a
Device Connector would join it; a Forge Energy machine is fed through the connector's converter,
the watts it draws becoming FE pushed into the machine each tick. Nothing hangs on the face, and
nothing else lands on the box. Goggles say what it is feeding and, for FE, how fast. An empty hand
opens the splice editor to move the landings; line, neutral and the knockout's conductors are its
points. Mounts on any face; wrench the face to turn the knockout to any of the four directions.
Recipe: a Power Grid Device Connector between two iron nuggets, a nugget below.

### Pull Box

A full-block cabinet for the big pipe: two knockouts on the top, bottom, left, right and back, each
taking conduit of any size, and a door on the front that opens the splice editor. It has no
terminals; like a blank-covered box it only joins runs to each other. Place it with the door
towards you (sneak to face it away).

**Gutter**: set a pull box directly under or directly over a breaker panel on the same wall and,
within a second, the box lays a short 4" **nipple** between one of its knockouts and one of the
panel's. Pull wire through the nipple exactly as through any run, right-click it with the wire, and
splice in the panel editor as usual. The nipple cannot be cut or picked up; it goes away when the
box or the panel does. That is how feeders too big for a 2" panel knockout get in: up the gutter.

### Wiring inside the walls

**Concealed runs.** Conduit bent from one knockout to another goes *through* the blocks between
instead of along their faces when either knockout is on a gang box set into a wall (see *Gang
boxes*), or when you sneak on the finishing click. It leaves each knockout square and runs in
straight legs, taking the turn that keeps the most of it inside solid blocks: from one inset box
to another on the same wall it is an L inside the wall, from a wall box up to a ceiling fixture it
climbs the wall and crosses the ceiling. Nothing shows on any surface, and it costs the same
conduit as the same length laid in the open. The run itself cannot be clicked, so its box stands
in for it: wire in hand on an inset box pulls a wire into the run on its knockout (and on through
anything beyond, as any pull does), wire cutters on any fitting the run ends on pull the last
wire back out, cutters on it again once it is empty take the run out, and sneaking with cutters
takes it out at once, wires and all. Breaking either box takes the run out too. The bender does
not touch a concealed run. The preview while you aim shows the legs through the wall.

**Routing it yourself.** Left alone the run takes the turn with the most solid cover, which
across a room may still mean a stretch through the air. To choose the way, start at the knockout
as usual and then click the wall blocks you want it to pass through, one after another: each
click lays the run into that block, turning at its centre, and leaves it waiting there for the
next; the knockout you finish on closes it. Every leg is routed the same way, so between two
clicked blocks it still keeps to solid cover where it can. Sneak for the clicks from a knockout
that is not on an inset box; from an inset box, or once the run is under way, a plain click on a
wall block is enough. The preview shows each leg before you click.

**Leaving the wall.** A concealed run ends on any knockout, so it leaves the wall wherever the
fitting it ends on is: a panel or a hung box on the wall's face, a fixture's mount knockout, a
chaseway sleeve end on the far face to carry on exposed in the next room. Only what lies inside
solid blocks is hidden; wherever the run crosses open air, coming out of the wall to that
knockout or across a doorway, that stretch is drawn as plain conduit for everyone, so a run out
of the wall into a panel shows the stub between them as it would in a real wall.

**Seeing it.** Wearing Engineer's Goggles, concealed runs and chaseway sleeves show through the
walls as translucent blue tubes, and a box set into a wall shows its knockouts, pale where free
and blue where a run lands, so you can see which one a click on the plate will take. Without goggles they are invisible, which is the point. The
**Show wiring in walls** key (H by default, under PowerGrid: Modernized in the controls) turns
the view off and on for those who live in their goggles.

**Recessed lights.** The **Recessed Can Light** and **Recessed Puck Light** are set into a block
the way a gang box is: click a solid ceiling, soffit or wall block with one and that block becomes
the light, still looking and sounding like the block it was, with a white trim ring and a glowing
lens flush in the face you clicked (half a pixel proud, like an inset box's plate). The can is
fourteen pixels across, the puck ten. Inside the block are a lamp socket, L and N, and three
knockouts, one under the lamp and one to either side, so a concealed run through the ceiling
lands on it without a fixture box: conduit clicked on the trim takes the nearest free knockout,
wire on the trim pulls into the nearest run, an empty hand opens the splice editor, a bulb in
hand fits the lamp and sneaking with an empty hand takes it out. It lights the room below from
the ceiling and throws its glow on the floor like any fixture. Breaking it gives back the light
and the block it was set into. Goggles with the wall view on show its knockouts through the
ceiling.

### Chaseway

A **Chaseway** is a sleeve through a solid block, for exposed conduit that has to cross a wall,
floor or ceiling without a hole in it: the run stops on one face and carries on from the other,
and the wall stays whole. Hold one and
right-click the face of a plain full block (stone, brick, concrete, planks, anything solid with
nothing inside it) and the block becomes a chaseway with a sleeve through it along that face's
axis, at the spot you clicked: each face has a three by three grid of sleeve positions, and the
sleeve takes the nearest. The block keeps its look, sound and drop and grows a small sleeve end
on both faces. Click a chaseway again with another one and it gets another sleeve, on any face,
as many as there are free positions. Each sleeve end is a knockout that takes conduit up to 2".
Land a run on one end from one room and a run on the other end from the next, pull a wire into
either, and it goes on through the sleeve into the other run by itself, in the same slot, and so
on down any chain of sleeves and runs until it comes out somewhere that is not a chaseway. There
is nothing to splice and nothing to open; pulling the wire back out of any run takes it out of the
whole chain.

**A chase.** Sneak while placing and the sleeve runs *along* the face instead of through it, the
way you are looking (level for a horizontal run, steeply up or down for a vertical one), through
the middle of the block, with nothing showing on the wall at all. Two chased blocks side by side
whose sleeves meet at the same spot join on their own, so a row of them is one chase down the
inside of a wall, floor or ceiling. Two sleeves in one block that cross each other (an X sleeve and
a Y sleeve on the same z, say) are one piece, an elbow or a tee, so a chase turns a corner or
branches; sleeves that miss each other stay separate, so two circuits can share a block.

**A box in the wall.** A gang box set into a wall block (sneak-place it on the block; see *Gang
boxes*) has its knockouts inside that block, and a sleeve ending against it near one of them gets a
short nipple to that knockout laid for it. The same goes for any fitting with a free knockout
within a few pixels of a sleeve end: a gang box hung on the wall with its knockout near it, a
custom fixture's mount knockout, a pull box, a panel. So a chase down the inside of a wall feeds the receptacles and switches on it with
nothing but their plates showing, and a chase across a ceiling drops into every fixture hung from
it. The nipple comes and goes with what it joins.

Break a chaseway and you get the block and every chaseway back.

### Wire Trough

A gutter on the wall, eight pixels tall, that conduit lands on from above, below and both ends.
Like a pull box it has no terminals; wires go through the conduit and are spliced inside. Troughs
placed to the viewer's right of the first join it as one row, up to six sections, with one splice
editor for the whole row opened from any section. Each section's top and bottom choose their own
knockouts: sneak and click the face with an empty hand to cycle six 2" (the six positions of a
panel's edge, so a trough over a panel lines up), twelve 3/4" in two rows, four 3" or two 4",
while nothing is on it. The ends of the row take 4". Every knockout has twenty-four landings, so
a 2-1/2", 3" or 4" run between troughs carries 18, 24 or 36 wires; to a box or a panel it still
carries that fitting's twelve.

Between a trough and a panel you run conduit by hand like any run: a panel has six knockouts
along its top and six along its bottom, so a trough over a panel feeds it through up to six
short runs, seventy-two wires. Taking a middle section out drops the sections to its right; the
first section takes the whole row with it.

### Terminal Cabinet

The Pull Box with twelve colour-coded lugs on its door. Any wire hangs on a lug, 500 kcmil THHN
included, and the editor offers the lugs as points, so a feeder that arrives as hanging wire is
spliced to conductors in a 4" run inside, and the other way round. Crafted from a pull box ringed
with copper nuggets.

### Conduit Switch

The same 6 x 6 pixel fitting as the socket with a toggle on top instead of a cord socket: one hub,
and the first two wires pulled through its run land on its **Line** and **Load** poles by themselves.
Right-click it with an empty hand to flip it; the toggle leans forward when on. Goggles show the
state. Like the socket it has a second knockout on the opposite edge, so it can sit in line on a run,
and sneak-clicking it opens the splice editor for both runs: put the switch in the hot and splice the
neutral straight through. Place and wrench it like the socket. It is a plain contact between the two wires, so put it in
the hot conductor of a lighting circuit and give the light its own conduit run back to a box.

### Disconnect

The heavy-duty disconnect: a grey wall box, 10 x 14 pixels, with a red handle on its right
side. Three poles, each a contact between a **Line** lug on the top edge and a **Load** lug on
the bottom edge; the handle throws all three at once. Handle up is closed (on), down is open.

- Two knockouts on the top edge and two on the bottom take conduit up to 2"; shift-right-click
  the switch with an empty hand to open the splice editor and land the run's conductors on the
  lugs, as in a panel. A neutral is spliced straight from one run to the other.
- Hanging wire lands directly on the six lugs, so it works without conduit too.
- Right-click with an empty hand to throw the handle.
- **Lockout**: right-click an open switch with a Breaker Lockout to padlock the handle; it will
  not move until someone shift-clicks the switch to take the lock off (the lock comes back).
  A closed switch cannot be locked.

Goggles show open or closed, the lockout, and the conduit on the knockouts. Placed like a
breaker panel: back on the wall you click, or facing you on a floor or ceiling.

### Rotary isolation switches

Two enclosures with the red knob on a yellow plate, both **four pole**: L1, L2, L3 and N thrown
together, so a three-phase load with its neutral is isolated entire.

- **Rotary Isolator**: two positions, OFF and ON. A Line lug per pole on the top edge and a Load
  lug on the bottom; OFF opens all four. The knob lies flat at OFF and stands up at ON.
- **Rotary Changeover Switch**: three positions, 1 - OFF - 2, the way a generator is brought in.
  **Source 1** lugs on the top edge, **Source 2** lugs up the side (the viewer's left), **Load**
  lugs on the bottom. Position 1 feeds the load from source 1, position 2 from source 2, and OFF
  between them from neither; the two sources are never joined. The knob leans left for 1, stands
  up at OFF and leans right for 2.

Right-click with an empty hand to turn the knob one position clockwise, round again past the end.
The same switches come in smaller forms too, four pole all of them: a **Rotary Isolator Cover**
and **Rotary Changeover Cover** for a conduit box, and a **Rotary Isolator** (two gangs wide) and
**Rotary Changeover** (three gangs wide) gang device for a gang box.
Two knockouts on the top edge and two on the bottom (and two on the changeover's side) take
conduit up to 2"; shift-right-click with an empty hand opens the splice editor, where the lugs
are the points, named by pole and group. Hanging wire lands straight on the lugs. A **Breaker
Lockout** goes on at OFF only and freezes the knob until it is shift-clicked off. Goggles show
the position and the lockout. Placed like a disconnect: back on the wall you click.

---

### Flexible Conduit

A whip, in 1/2", 3/4" and 1", that hangs from one knockout straight to another instead of
following blocks, for the places a rigid run cannot go: a crane boom's pivot, a drawbridge, a
ship against a dock. Its two ends may be on different physics bodies or one on the ground, and
it follows both wherever they move; it is never routed, extended or merged. Click one knockout,
then the other, up to 16 blocks apart. Wire is pulled through it like any run, up to its size's
capacity, and the pulled wires connect across however the two ends move. Recipe: a conduit of
the size between two string, for two.

**A whip on the end of a run.** The vibration break before a motor: click the open end of a
rigid run with flexible conduit of the same size, then the motor's knockout (or the knockout
first and the run's end second), and a whip hangs from the run's end to the knockout, sagging.
The rigid run is not touched: its legs stay exactly as laid and the bender works them as ever,
while the run is closed on the knockout through the whip, so wire pulls through both in one go
and the whip's wire is the run's. Cutters or wire on the whip work the run. Breaking the run, or
cutting it, takes the whip down with it and gives the flex back. A run takes one whip, at its
end.

### NEMA receptacles and cords

Four NEMA configurations beyond the duplex receptacle (which is a 5-15R): **5-20R** (125 V, two
poles, line and neutral, the T slot), **6-20R** (250 V, two lines), **14-20R** and **14-50R**
(125/250 V, three poles: two lines and a neutral, the 50 A one the range and RV outlet). Each is a
gang device, wired in the splice editor by its points, and each takes only a cord of its own
plug: a **NEMA 5-20**, **6-20**, **14-20** or **14-50 Cord**. Power Grid's copper cord is a 5-15
and goes into the duplex and the 5-20R; nothing else. A cord of the wrong plug is refused with a
message naming the receptacle.

A NEMA cord is used like Power Grid's: click the receptacle, then the machine (a 14 cord into a
two-terminal machine carries its two lines and leaves the neutral unmade). Between its two plugs
it does not hang in the air: with a floor under both ends it drops to the floor, snakes across it
the way a cord lies when it is thrown down, and climbs to the far plug; with no floor it hangs.
Its hit box follows the body, so it is picked up where it is seen.

**Extension cords.** Click the ground with a NEMA cord and a **Cord End** goes down there, the
cord's own receptacle lying on the floor; with a plug already pending the cord runs to it. The
next cord of the same plug clicks the end and carries on, so a run of cords crosses a room or a
yard end to end, each lying where it fell. A cord end has no item: breaking it takes the cords
plugged into it down with it. Cords come from a copper cord and a copper nugget a pole (the 14-50
from an ingot and a nugget); receptacles like the duplex, a nugget more a pole and an iron plate
for the 50 A.

## 4. Breaker panels

Seven wall-mounted load centres. The rating is the main breaker's job and the largest breaker any
space accepts. The lug count is how many line conductors feed the panel.

| Panel | Largest breaker | Lugs | Branch spaces |
| --- | --- | --- | --- |
| 200 A | 200 A | 1: Line + Neutral | 8 |
| 400 A | 400 A | 1 | 12 |
| 800 A | 800 A | 1 | 12 |
| 200 A Split-Phase | 200 A | 2: L1, L2 + Neutral | 12 |
| 400 A Split-Phase | 400 A | 2 | 12 |
| 400 A Three-Phase | 400 A | 3: L1, L2, L3 + Neutral | 12 |
| 800 A Three-Phase | 800 A | 3 | 12 |

The main space sits at the top. Branch spaces run in two columns, odd circuits on the left, even on
the right, top to bottom. **Without a main breaker the panel is dead.**

### Lugs, rows and multi-pole breakers

Each row of spaces sits on the next lug down the panel, both columns of a row on the same lug, and
the sequence repeats: on a split-phase panel rows alternate L1, L2, L1, L2; on a three-phase panel
they cycle L1, L2, L3. A single-pole breaker in any space gives you that row's lug against neutral.

Breakers also come as **2-pole** and **3-pole** (craft that many single-pole breakers of one frame
with an iron nugget). A multi-pole breaker takes that many poles' worth of *rows in one column*
and puts each pole on the next lug: a 2-pole in spaces 1 and 3 of a split-phase panel gives L1 and
L2, 240 V across its two circuit points. All its poles share one handle and trip together. Its name is the
spaces it spans, "Circuit 1/3", and each space is still its own circuit point in the editor.

- A 2-pole breaker fits split-phase and three-phase panels; a 3-pole only three-phase.
- The **main** must have as many poles as the panel has lugs: a 2-pole main in a split-phase
  panel, a 3-pole main in a three-phase one.
- With a breaker in hand only the spaces it would fit are outlined.

### Panel cover

A **Panel Cover** (four iron plates) is a door for any panel: right-click the front with it to fit
it, and it closes over the head and every extension, hiding the breakers. Click the closed door to
open it; with it open the breakers work as usual, and a sneak-click on the frame or on any empty
space closes it again (a sneak-click on a breaker still pulls the breaker). Sneak-click the closed door to take the cover off. Nothing goes into or out of a panel
while the door is shut.

### Panel extensions

A panel is one block, six rows a column, twelve spaces, and a service with many circuits soon
wants more. The **Panel Extension** block adds rows: place it directly under the panel, on the same wall, and the panel
grows by its row count again (twelve more spaces) on the same bus, numbered on from the head's. A
second extension goes under the first; two is the limit, 36 spaces. Breakers may span down into an
extension, and are installed, flipped, pulled, locked, labelled and wrench-set on whichever block
they show on. The extension has six knockouts along its bottom and two down each side; it covers
the head's bottom knockouts, so those must be free before it goes on. Its front opens the same
splice editor. Take an extension out and the breakers in it drop, with any extension below it.

### Breakers

Breakers come as four **frames**: 1-50 A, 51-200 A, 201-400 A and 401-800 A. The frame is the
physical breaker; its **trip rating** is set once it is in the panel. Hold a **wrench**, look at the
breaker and scroll, or click it for the settings board. The 1-50 and 51-200 frames set in 1 A
steps, 201-400 in 5 A, 401-800 in 10 A. A new breaker starts at the top of its frame.

Every frame takes one row of a column per pole, so a breaker's rows are its poles: a 3-pole 800 A
breaker takes three rows, the same as a 3-pole 20 A. A pole sits on each row of its span and each
row is its own circuit point.

- With a breaker in hand every free space it fits is outlined and the one under the crosshair is
  bright. Right-click a space to plug it in. New breakers start OFF.
- Right-click a breaker with an empty hand to flip it. A tripped breaker goes to OFF on the first
  click and ON on the next, like the real thing.
- Shift-right-click a breaker with an empty hand to pull it.
- Any frame up to the panel's rating fits any space with a free row below it for each further
  pole, including the main, which is a single space whatever the frame.

### Trip curve

The same curve applies to every rating, scaled by how far over the rating the current is:

| Load (× rating) | Time to trip |
| --- | --- |
| at or below 1.0 | never |
| 1.05 | 58 s |
| 1.1 | 29 s |
| 1.25 | 11 s |
| 1.5 | 4.8 s |
| 2 | 2.0 s |
| 3 | 0.75 s |
| 4 | 0.4 s |
| 8 and above | instant |

Overloads add up: repeated short surges can trip a breaker that a single one would not. A breaker
that came close to tripping is fully reset after about 12 s at normal load. Tripping sparks and plays
the breaker sound.

### Blanks, locks and labels

- **Breaker Blank**: right-click a free space with it to fill the space. Pull it like a breaker.
- **Breaker Lockout**: right-click an installed breaker with it. The handle is frozen and will not flip
  by hand, but the breaker still trips on overload. Shift-right-click the breaker to take the lock off.
- **Labels**: rename a name tag in an anvil and right-click a space with it, or use the **Label
  Maker** below. The label shows in goggles, in messages and in the splice editor ("Circuit 3
  (Kitchen)"). A plain name tag clears the label. Tags are used up.

**Label Maker.** No anvil: sneak-right-click it, type the label, and right-click whatever takes a
name tag with it, a breaker space, a closed panel door, a switchgear or gear cell, a controls
cabinet, a fire alarm device, any device with a network jack. It prints the same label as often as
you like and is never used up. Clear in its screen and it prints blanks, which clear labels the
way a plain tag does.

**Device labels.** A name tag or the label maker on any block with a Cat6 jack, a line voltmeter
or ammeter, a VFD or drive, a radio, a rangefinder, a station, a redstone port, labels the device.
Goggles show the label under the device's title, and on a controls cabinet's internal network the
label is the name the PLC knows the device by: a voltmeter labelled "Main V" is `Main_V` in the
Device call picker, `call("Main_V", "getVoltage")` in Lua and `Main_V.getVoltage()` in Rungs,
instead of `voltmeter1`. Letters, digits and underscores are kept and anything else becomes an
underscore; two devices with the same label get `_2`, `_3` after the second. A plain tag clears
the label and the device goes back to its numbered name.

### Ground and GFCI

Every panel has a **Ground** point in its splice editor beside Line and Neutral, bonded to the
neutral inside the panel (the main bonding jumper). Splice the green conductor of the feeder and
of every branch run to it, the way you splice the neutrals, and run grounds out to the equipment:
a load that faults from a hot to its ground then comes home through the panel's ground, and
goggles on the panel show how many milliamps are doing so.

The **1-50 A GFCI Breaker** (a 1-50 A breaker, redstone and a copper nugget) is a single-pole
breaker with a second point in the editor, **Circuit n N**, beside its circuit point: the
circuit's neutral lands there, on the breaker, and the breaker carries it to the bar. On top of
its overcurrent curve it trips whenever 50 mA or more goes out on its hot and does not come back
on that neutral, which is what a fault to ground looks like, and also what a neutral landed on the
bar instead of the breaker looks like, so land it on the breaker. The **2-Pole** and **3-Pole
GFCI Breakers** (the 2-pole and 3-pole 1-50 A breakers, the same way) do the same across their
poles: the one neutral point sits on the head space, and the breaker sums what goes out on every
pole against what comes back on that neutral, so a 240 V load with a neutral, or a three-phase
one, is protected as a whole. A balanced load with no neutral conductor reads zero and never
trips on the fault test, as on the real thing; use one for the overcurrent protection and the
test when a neutral is run. Ground is never part of it, as
on the real thing; a panel's ground current is only shown in goggles. Breakers from before 0.80.0
need their neutrals moved onto the breaker, or they trip under load.

The electrical inspector reads the code as well as your license: a panel with nothing on its
ground point, or a lug block in a switchgear cell with no ground bar bonded to it, fails the
inspection (see below).

### Wiring a panel

Panels have no exposed terminals. Wiring comes in through **conduit knockouts**: four across the top
edge, four across the bottom and two on each side. Land a run on a knockout, pull wire, then right-click the panel
front **outside the breaker spaces** with an empty hand to open the splice editor. Its points are:

- **Line**: feeds the main breaker.
- **Neutral**: a plain junction for every return conductor.
- **Circuit 1 .. N**: each fed from the bus through its own breaker.

Splice pulled wires to those points exactly as in a conduit box.

### Goggles

Goggles list every space: label, rating, handle position (ON / OFF / TRIPPED), live current, and
LOCKED where a lock is hung, followed by the knockouts in use and a splice count.

### Switchgear

A **Switchgear Section** is a floor-standing cabinet with a **2000 A three-phase bus** and a
single 3-pole breaker space in the door. Put sections in a row, all facing the same way, and their
buses join through hidden bus bars: the row is one lineup on one bus. Goggles on any section say
how many sections share it.

- Knockouts: four on top, four underneath. Points in the editor: **L1 bus, L2 bus, L3 bus,
  Neutral bus** and **Load L1, L2, L3** (the breaker's load side).
- Land the incoming feed on the bus of any section. To have a **main breaker**, land the feed on a
  section's load side instead: that breaker then sits between the feed and the bus.
- Every other section feeds one three-phase load through its breaker: splice the outgoing run to
  Load L1..L3 and the neutral to the neutral bus.
- A **Cat6 jack** low on the door puts the section on the controls network: a controls cabinet
  on the same network sees it as a `Q` tag (see the HV section below, which lists the tags), a
  Protective Relay module can watch and trip it, and an HMI can show it.
- Any 3-pole frame goes in the door; set its rating with a wrench, flip it, lock it and label it
  exactly like a panel breaker. Blanks fit too. The door takes breakers and blanks only: for
  fuses, switches, contactors, starters, meters and bars, use a **Switchgear Cell** (below), which
  takes every module and joins a section's row through a bus duct.
- The bus bars between sections carry 2000 A and burn out like any wire past that.
- A **Bus Duct** standing on a section joins its bus (see below).
- **Compartments stack.** A section placed on top of a section facing the same way is the next
  compartment of the same vertical section, up to three high, as real gear carries two or more
  breakers in one cubicle: the cabinets run together with no knockouts between them, a vertical
  bus riser joins the compartment to the bus below, and each compartment keeps its own breaker,
  load terminals and door. The knockouts left are on the top of the top compartment and under
  the bottom one. Goggles count every compartment in the lineup; `getInfo()` adds `compartment`
  (1 at the top). PLC `Q` numbers run along the row and, within a vertical section, from the top
  compartment down. The riser carries the same 2000 A as the bars between sections, so a
  heavily loaded stack can burn a bar a single row would not.

**Remote operation.** With a breaker in the door, the section's splice editor has twelve
**Control** terminals for 120 V control wiring from a controls cabinet:

| Terminals | What they are |
| --- | --- |
| **C1, C2** | Close coil. A pulse closes the breaker when the spring is charged; holding it on does not pump a breaker that trips back out |
| **O1, O2** | Trip coil. A **shunt trip** opens the breaker while energised and wins over a close. A wrench on the breaker face makes it an **undervoltage release** instead: the breaker opens, and cannot be closed by hand or coil, whenever these have no supply |
| **M1, M2** | Spring charging motor, a 100 W load. Supplied, it charges the closing spring in 2.5 seconds; a hand on the handle charges it too, so a section with no motor wired is still worked by hand, and a remote close spends the charge |
| **13, 14** | Auxiliary contact, closed with the breaker |
| **21, 22** | Auxiliary contact, open with the breaker |
| **S1, S2** | Closed while the spring is charged |

Goggles add a line per section: the trip option, the spring, and the volts on any coil something
is wired to. The breaker still trips on its own curve and resets like any breaker; a remote close
from tripped resets it. A section is also a ComputerCraft peripheral and an OpenComputers
component, `powergrid_switchgear`: `getInfo()` (state, closed, tripped, locked, current, rating,
label, lineup, charged, trip, coil volts), `getState()`, `isClosed()`, `isTripped()`,
`isLocked()`, `isCharged()`, `getCurrent()`, `getRating()`, `getLabel()`, `getLineupSize()`,
`getTripMode()`, and `close()` and `open()`, which act like the coils and return whether the
breaker moved.

**HV Switchgear Section.** The same section for a 2.4 to 10 kV class bus, in a darker cabinet
with a red class band: the breaker is a **draw-out** unit with no handle, and the 3-pole frame
you put in the door is its **trip unit**, so its rating and curve are set exactly as on a
section. What changes:

- A frame goes in **racked out**, in the test position, with its poles off the bus. An empty
  hand on the breaker face **racks it in** (and charges the closing spring by hand) or racks it
  out again; only an open breaker moves, and a racked-in breaker cannot be pulled.
- Nothing closes or opens it by hand: the close and trip coils above, a computer's `close()`
  and `open()`, or a PLC do. The computer methods gain `isRackedIn()`, `rackIn()` and
  `rackOut()`, `getState()` says `racked_out` while it is drawn out, and `getInfo()` carries
  `hv` and `racked`.
- The **Cat6 jack** low on the door, the same as a plain section's. A controls cabinet on the
  network sees every switchgear section, plain or HV, as PLC tags `Q1`, `Q2`.. in position
  order (the PLC editor's tag list shows which is which): `Q1` or `Q1.CLOSED`, `Q1.OPEN`,
  `Q1.TRIPPED`, `Q1.CHARGED`, `Q1.RACKED`, `Q1.LOCKED`, `Q1.A`, `Q1.RATING` to read, and
  `Q1.CLOSE`, `Q1.OPEN` (a pulse on the coils) and `Q1.RACK` (1 in, 0 out) to write.
- HV sections join buses with HV sections only; a plain section beside one stays separate.
  Bus duct and the Switchgear Cell join an HV row as they do a plain one.
- Recipe: a Switchgear Section between bus bars, iron plates and a network jack.

**Protection.** Every section, plain or HV, reads its bus volts (L1 to neutral) and the real
power through its breaker in kilowatts: `getVoltage()` and `getPower()` for computers, `volts`
and `kw` in `getInfo()`, and `Q1.V` and `Q1.KW` as PLC tags. A **Protective Relay** module in a
controls cabinet on the section's network (see the cabinet's modules) trips the breaker on
overcurrent, undervoltage or reverse power, the way a relay in a real switchgear cubicle does;
the breaker's own frame still trips on its curve underneath it.

### Bus duct

Bus duct carries L1, L2, L3 and a neutral through a steel housing from block to block, 2000 A,
without conduit or wire.

- **Bus Duct**: one block of duct. Placed, it runs the way you look (up and down included);
  clicking the end of a duct continues the run; sneak to lay it along the face you click. Segments
  join end to end by themselves wherever a segment's axis points at another, so a corner is just a
  segment turned the other way. Nothing lands on a duct.
- **Bus Duct End Feed**: a box with four lugs on its front (L1, L2, L3, N) and a knockout top and
  bottom. Feed it by hanging wire on the lugs or by conduit spliced to them in the editor (bare
  hand on the front). A duct pointing at any face but the front joins the lugs.
- **Bus Duct Plug-In Disconnect**: snaps onto any face of a duct (it will not place anywhere else)
  and comes off with the duct. Three contacts from the duct to three load lugs, the neutral
  straight through to a fourth, a red handle that throws the three, two knockouts for the load's
  conduit, and a lockout like the disconnect's. Hanging wire lands on the four lugs too.
- **Bus Duct Plug-In Breaker**: the same unit with a 3-pole breaker for a handle (crafted with a
  401-800 A 3-pole breaker in place of the lever). Set its trip rating, 10 to 800 A, with a
  wrench on the top of the unit; it trips on the panel's curve, the handle drops half way, and a
  bare hand resets it to off before it will go on again. It has the same twelve **Control**
  terminals as a switchgear section (close and trip coils, charging motor, auxiliaries and spring
  contact; see Switchgear above); a wrench click on the unit sets its trip coil to shunt trip or
  undervoltage release.
- A duct pointing down onto a **Switchgear Section** joins its bus, and one pointing down onto (or
  up into) a **Switchgear Cell** joins the middle port of that cell's top (or bottom) edge.

Goggles on a duct show each line's voltage to the neutral.

### Custom switchgear

A **Switchgear Cell** is a cabinet, open at the front, with a 3 x 3 grid of slots behind the
opening. Cells placed next to each other, facing the same way, are one lineup, in any shape:
a slot's ports on a cell's edge join the matching ports of the next cell through hidden bus bars
(2000 A). You wire a lineup by what you put next to what, like real draw-out gear: two slots
connect across their shared edge where both offer the same conductor there.

What goes in a slot (right-click the slot with the item; sneak-click with a bare hand takes it
out; a wrench turns it a quarter turn; a name tag labels it):

| Item | Offers | Where |
| --- | --- | --- |
| **Copper Bus Bar** | L1, L2, L3 | every side; shares its slot with a neutral bar and a ground bar |
| **Neutral Bar** | N | every side; shares its slot with the bus bars and a ground bar |
| **Ground Bar** | G | every side; shares its slot with the bus bars and a neutral bar |
| **Lug Block** | L1, L2, L3, N, G on five lugs | fed from above and from either side; nothing below |
| any **3-pole breaker** | L1, L2, L3 switched; N, G straight through | lines above, loads below; rating by wrench, handle, lockout, label as in a panel |
| **Fuse Set** (100, 200, 400, 800 A) | L1, L2, L3 fused; N, G straight through | lines above, loads below; a blown set is scrap, take it out and fit a new one |
| **Switch Unit** | L1, L2, L3 switched; N, G straight through | lines above, loads below; bare hand throws it, lockout on an open switch |
| **Contactor** | L1, L2, L3 switched; N, G straight through | lines above, loads below; pulled in by 120 V on its coil terminals A1-A2, or by the cell's redstone signal while nothing is wired to them |
| **Combination Starter** | L1, L2, L3 switched; N, G straight through | lines above, loads below; a 1-50 A breaker, a contactor and an overload relay in one, see below |
| **Metering Unit** | L1, L2, L3, N, G straight through | lines above, loads below; goggles and computers read volts, amps and watts per phase |

The neutral and ground run behind every switched unit, line side to load side, the way the buses
run behind the units of real gear: a lug block under a breaker gets its neutral and ground from
the bars above the breaker. Bars share a slot: put a copper bus bar in, then a neutral bar and a
ground bar on the same slot, and the slot carries all five conductors to every side. Sneak-click
takes every bar out together.

The usual layout is a row of bus bars across the top of the lineup, each slot with its neutral
and ground bar too, breakers in the middle row under the bus, and lug blocks in the bottom row
under the breakers. Feed the lineup through a lug block (conduit on a knockout, spliced
in the editor, or hanging wire on its lugs) that sits under a bar, or drop a **Bus Duct** onto the
middle of a cell's top edge where a bar waits for it. Each cell has three knockouts on top, three
underneath and two on each side, all 4"; the splice editor (bare hand on the frame) lists the lugs
of every lug block in that cell.

Goggles on a cell list what is in each slot with its state and current.

**Contactor coils.** Every contactor and starter has control terminals in the cell's splice
editor, under its slot: **A1** and **A2**, its 120 V coil, and **13** and **14**, an auxiliary
contact that closes with it; a starter has the overload relay's **95-96** (closed until it
trips) and **97-98** (closed once it has) as well. Run a conduit from a controls cabinet to a
knockout of the cell and splice a cabinet output, relay contact or rung's Line to A1 and the
neutral to A2, and that one contactor pulls in and holds while the coil sees 84 to 132 V, exactly
like a contactor module in the cabinet; wire the auxiliary back to a cabinet input to prove it.
A contactor nothing is wired to still follows the cell's redstone signal, so old lineups keep
working, and goggles say which it is doing ("coil 118 V" or "redstone coil").

The **Combination Starter** (a 1-50 A 3-pole breaker, a contactor and an iron plate) is a motor
starter in one slot. Its one setting, the wrench value box, is the motor's full-load amps: the
breaker part trips instantly at eight times it (a short), the overload relay trips on the thermal
curve at anything over it (a stalled motor), and the contactor part follows its coil (A1-A2, or
the cell's redstone signal while unwired) between them. An overload trip shows red on the unit and
in goggles, opens 95-96 and closes 97-98; a bare hand resets the relay, and only then does the
handle throw again. A breaker trip resets like any breaker's.

The bars are rated like the hidden bus bars between cells: 2000 A through a copper, neutral or
ground bar burns it out, with sparks and a bang, and the slot is empty afterwards. Fit the lineup
with a breaker or fuses on the incoming side if the source could deliver that.

**Ground.** A lug block has a fifth, green lug for the ground, and the **Ground Bar** carries it
across the lineup the way the neutral bar carries the neutral; the inspector wants a ground bar
bonded to every lug block (see the inspector). Put the ground bar beside or over the lug blocks,
or run one along the bottom of the lineup under them.

**Computers.** A cell is a ComputerCraft peripheral and an OpenComputers component,
`powergrid_gear_cell`: `getSlots()` describes every slot (kind, label, state, closed, current,
rating, a contactor's or starter's coil, coilWired and coilVolts, and a metering unit's voltage,
phase current and power tables), with `getSlot(n)`,
`getKind(n)`, `getState(n)`, `getCurrent(n)`, `getRating(n)`, `getVoltage(n, phase)`,
`getPhaseCurrent(n, phase)`, `getPower(n, phase)` and `isPowered()` for the pieces. The PLC
reaches the same methods through a Device call on `powergrid_gear_cell1`.

### Rectifier

A six-pulse diode bridge in the load bank's wall cabinet: L1, L2, L3 low on the door, **DC +**
and **DC -** high on it, four conduit knockouts, and a value box on the door for the smoothing
capacitor (0 to 500 mF, wrench). It bridges the AC side to everything that only understands direct
current: a bus duct feeds a rectifier, the rectifier feeds Power Grid's DC pump, batteries,
regulators or anything else that reads a polarity.

- On three phases the output is about 1.35 times the line-to-line voltage (280 V from a 120 V
  per phase supply), six-pulse, with the ripple the capacitor leaves. Feed any two of the AC lugs
  for a single-phase full-wave bridge; the ripple is deeper and the capacitor matters more.
- On a direct-current feed it simply passes it, less two diode drops of about a volt each.
- The diodes are real: a microamp of leakage, two milliohms of silicon, a kilovolt before they
  break over, and their loss (about two volts times the current) heats the cabinet, which goggles
  show along with the DC volts, amps and watts out.
- Recipe: redstone across the middle of an iron and copper plate frame.

### Capacitor Bank

Three capacitors in delta between L1, L2 and L3, in the same cabinet, behind a handle on the door
that puts the bank on the line or takes it off (bare hand; sneak-click opens the splice editor).
The value box on the door sets each capacitor, 10 to 5000 µF (wrench).

- On an alternating line the bank draws a leading current, which cancels the lagging current of
  the motors and transformers upstream of where it hangs. That is power factor correction: with
  the bank in, the CT cabinet metering the feeder reads less current and a power factor nearer
  one for the same real power. The motor and transformer models have real inductance, so this is
  the solver doing it, not a number.
- Goggles show whether it is in, the capacitance, the line-to-line voltage, the frequency, the
  current per capacitor and the reactive power it supplies in kvar (V × I of a capacitor is all
  reactive). Switch banks in until the feeder's power factor stops climbing; past that it goes
  leading, which the meter also shows. 1000 µF per capacitor is about 0.9 kvar per phase at 120 V
  and 10 Hz, roughly what one loaded Three-Phase Motor wants.
- A Contactor slot in a switchgear cell, or a plug-in disconnect, switches a bank by redstone or
  by hand like any other load; several banks are steps.
- On direct current the capacitors charge once and then sit there.
- Recipe: paper and copper plates in an iron plate frame.

### Transformers

Fourteen nameplates, each a fixed high-side and low-side voltage, in four kinds of housing sized
after Create: PowerPlantGrid. A unit is one block whose model spills into the blocks around it;
those cells are filled with invisible parts that break with the unit, so place it with the room
free (a tank needs the block above, the substation units a ring around them).

| Housing | Nameplates | Wiring |
| --- | --- | --- |
| Pole can | 480 V/240 V, 1 kV/240 V, 10 kV/240 V, 35 kV/240 V | Stand it on the ground or place it against a pole to hang it. Hanging wire on the HV bushings on the lid (H1, H2) and the LV studs on the front (X1, N, X2). |
| Pad tank | 1 kV/240 V, 10 kV/240 V, 1 kV/208 V, 10 kV/208 V, 10 kV/480 V | Hanging wire on the lid bushings: tall HV at the back, short LV at the front. |
| Substation | 35 kV/480 V, 35 kV/10 kV, 100 kV/35 kV | Same, on a much bigger tank with radiators. |
| Dry-type cabinet | 480 V/240 V, 480 V/208 V | Conduit knockouts underneath and low on the front; splice inside like a panel. |

- A 240 V low side is split-phase: X1 and X2 are 120 V either side of the centre tap N. A 208 V or
  480 V low side is three-phase line-to-line: X1, X2, X3 are 120 V (or 277 V) each against X0, from
  a delta primary H1, H2, H3.
- **Taps**: two value boxes on the front of the base block, HV on the left and LV on the right.
  Scroll or click them to move that winding in 2.5% steps up to 10% either way. Changing a tap
  while that winding is live arcs and shocks you: there is no on-load tap changer.
- **Heat**: a unit heats with its copper losses and has a thermal limit sized to its rating, so a
  25 kVA can feeding a 100 kVA load cooks. A pole can's cutout **fuses** blow on sustained overload
  (a quarter over the rating, on the breaker curve); sneak-click the can to fit new ones.
- **Network jack**: low on the front of every unit. Computers see it as `powergrid_transformer`
  with the nameplate, rating, tier, both taps and their nominal voltages, every leg's voltage and
  current, the temperature, the cutout state and the HV tap target.
- **Tap tiers**. Tier 1 (pole cans, dry-types): taps by hand on the value boxes, dead only.
  Tier 2 (pad units): a **Tap Changer Drive** bolted to the tank moves the HV tap for you, but the
  unit must be dead; live, it arcs and the drive stalls. Tier 3 (substation units): an on-load tap
  changer, the same drive moves the tap live, one step every two seconds.
- **Pole cutouts**: every pole can has fused cutouts on its high-side bushings. Sneak-right-click the
  can with an empty hand to pull them open (the high side goes dead, so the taps can be worked without
  an arc) and again to close them. Goggles show whether they are open.
- Nameplates for the AC fork's generators: Pad 3.5 kV / 480 V, Pad 8 kV / 480 V and Substation
  35 kV / 8 kV (a step-up when fed from the low side).
- Three-phase units are delta on the primary, which only makes sense with an alternating feed. On
  stock DC Power Grid three DC sources on H1, H2, H3 are a dead short across the delta.
- Goggles show the taps and their voltages, the kVA rating and low-side current, and each leg's
  voltage against neutral and its current.
- On the regular (DC) Power Grid these pass DC at the ratio, as Power Grid's own transformer does.
  On the AC build they carry the phases.

---

### Tap Changer Drive

A gearbox that bolts to any cell of a tier 2 or 3 transformer: click the tank's side with it and
its shaft points away from the tank. Give the shaft rotation from any Create source and every
full turn is one attempt to move the HV tap one step towards the **target** on the drive's value
box, which a computer can also set through the transformer's jack. Goggles say what the last turn
did: stepping, at target, winding live (tier 2 must be dead first), or no drive (tier 1). It
draws a little stress while turning. A servo with a computer behind it makes a voltage regulator.

## 5. Safety

Working on live wiring hurts.

- Adding or removing a splice, or landing a run, on a terminal above **50 V** shocks you. Damage
  grows with voltage, from half a heart at 50 V to ten hearts around 800 V.
- Cutting a conduit, or pulling a wire back out, while it carries more than **1 A** shocks you,
  scaled by current.
- The edit or cut still happens. If it kills you, the death message says you forgot your lockout
  tagout. Flip the breaker first, and hang a lock on it.

---

## 6. Devices

All four devices have a built-in Cat6 jack (the cyan terminal, section 7) and **two conduit knockouts**
in addition to their ordinary terminals, so they can be wired either way. Right-click a device body
with an empty hand to open its splice editor; the points are the device's own terminals. The wrench
rotates them as usual.

### Digital Voltage Regulator

A computer-controlled DC source, in two sizes: the **2 kV** unit (this is the block that used to be
called the Variable Frequency Drive; its id, `vfd`, and its peripheral name, `powergrid_vfd`, are
unchanged so old worlds and scripts keep working) and the **8 kV** unit, crafted from a 2 kV unit
between copper coils over a transformer core. Two input terminals (+ / −) take power; two output
terminals (+ / −) deliver a commanded voltage. On the AC build the Three-Phase Drive is the real
variable frequency drive.

- Output voltage: −2000 V to +2000 V on the 2 kV unit, −8000 V to +8000 V on the 8 kV unit
  (negative reverses polarity). `getLimits()` reports the unit's ceiling.
- Goggles show a status line under the output: running, output disabled, no input voltage, input
  wired backwards, setpoint 0 V, input too low for the setpoint, holding the current limit,
  input sagging, or braking. If nothing comes out, the line says why.
- Wire the input backwards (+ and - swapped) and nothing comes out while the drive heats until it
  fails; the status line says so.
- Output current limit: 0 to 20 A. The drive backs off to hold the limit and to avoid dragging its
  input down.
- Braking. A motor coil keeps its current flowing when the output drops, and the regulator's
  converter is a transformer, which would carry that current straight back into the supply
  multiplied by the ratio: a 45 A motor dumped into a weak line put 64 kV on it. So a reverse
  current now opens the converter path and closes a braking resistor across the output, sized
  so the coil's current stays within the current limit and never more than the unit's ceiling
  voltage appears across it. The coil's energy is burnt in the regulator (watch its heat if you
  brake a big motor every few seconds); the supply sees none of it. The status line says
  "braking" and the goggles show the resistor's current and power while it lasts, which is a
  few ticks. Disabling the output closes the resistor too, so a coil never floats.
- Output can be enabled or disabled. Goggles show the setpoint and the measured input and output.

### Analog I/O Module

Four **analog outputs** (red terminals) that put out a commanded voltage of −24 to +24 V, four
**analog inputs** (green terminals) that sense a voltage, and one **Common** terminal (blue) that both
sides are referenced to.

### CT Cabinet

Sneak-right-click the cabinet with an empty hand to zero its energy counters.

A wall cabinet with four current transformers for power monitoring. It has no exposed terminals:
wiring comes in through eight knockouts (four top, four bottom) and is spliced in its editor, like
a panel. The points are:

- **Reference**: the conductor every channel's voltage is measured against (normally neutral).
- **CT n In / CT n Out** for channels 1 to 4: run a feeder in on In and out on Out. The channel
  reports the current through it (positive In to Out), the voltage of In against Reference, the
  power, and the energy accumulated since the last reset.

Right-click the cabinet with an empty hand to open it: the readings sit above the splice rows.
Goggles show the same lines. Energy is kept when the world reloads and can be zeroed from a
computer. The cabinet has a Cat6 jack for the network.

**Sealing it.** A **Utility Lock** (an iron ingot, an iron nugget and a copper nugget) right-clicked
on the cabinet seals it the way a utility seals a meter cabinet, under a new serial number every
time it goes on. Nobody opens it, changes its splices, lands conduit or Cat6 on it, zeroes it,
wrenches, picks up or breaks it while the seal is on. The seal is not a lock: anyone breaks it by
hand. Sneak-click the cabinet and it tells you the seal's number and who fitted it; sneak-click
again within five seconds and the seal comes off into your hand. From then until a new seal goes
on, goggles show that number and who broke it, so a utility reading its meters can see which
cabinets were opened. Goggles on a sealed cabinet show the number and who fitted it.

### Air conditioning

A split system, the way a house has one: a **Condenser** outdoors, an **Air Handler** indoors, a
**Thermostat** on the wall, and two refrigerant lines between the units. The condenser is the
biggest load in the building, which is the point: it is what sizes the service, trips a breaker
chosen too close, and shows up on the CT cabinet.

**The units.** Both stand on the floor, their fronts to you when placed (sneak to turn them
round). Each has knockouts on its right side for conduit and two **line ports** on its left: a
small copper one for the **Liquid Line (3/8")** and a bigger black one for the **Suction Line
(3/4")**. The lines are laid exactly like conduit, from a port, along blocks and strut, to the
same port on the other unit, and the bender shapes them; they are tubes of refrigerant, so no wire
goes through them and no knockout takes them. Nothing cools until both lines reach the other unit.

**Wiring.** The condenser's points are **L1** and **L2**, its 240 V feed, and **Y** and **C**, the
24 V call that pulls its contactor in. The air handler's are **L1** and **L2** and the thermostat
terminals **R**, **C**, **Y**, **W** and **G**. Feed each unit from a 2-pole breaker, the condenser
through a disconnect if you like. Run four wires from the thermostat's gang box to the air
handler and splice them R to R, Y to Y, W to W, G to G. Run two wires from the air handler to the
condenser and splice Y to Y and C to C: a point takes more than one splice, so the thermostat's
Y and the condenser's Y both land on the air handler's Y.

**The thermostat** is a gang device like a switch. Click it to step the mode, off, cool, heat,
auto; a wrench turns the setpoint up two degrees and a sneaking wrench turns it down. It reads
the room the nearest air handler within twelve blocks keeps, or the biome's air if there is none,
and closes R to Y when the room is a degree and a half over the setpoint in cool or auto, R to W
when it is that far under in heat or auto, and R to G with either. Its display shows the room,
the mode and the setpoint, with a blue lamp while calling for cooling and an orange one for heat.

**What happens.** The air handler's transformer puts 24 V on R and C once it has power. A call on
Y runs the blower and, through the two wires to the condenser, the compressor, which starts at
five times its running current for half a second, then draws fifteen amps. A call on W runs the
blower and a five-kilowatt heat strip; G alone runs the blower. The compressor runs at least ten
seconds and rests at least ten, as an anti-short-cycle timer would have it. The room starts at
the biome's temperature, from the thirties in snow through seventy in plains to the hundred and
twenties in a desert, is pulled down while cooling and up while heating, and drifts back
outdoors between cycles, so the system cycles. In a plains biome the room sits at seventy-one and
the thermostat starts at seventy-two, so nothing calls until the setpoint is turned down, or up
past the room for heat. The editor on either unit shows its state, the
room and the outdoor temperature, and whether its lines are laid; goggles show the same.

### Three-Phase Motor (AC build)

A Create generator like Power Grid's electric motor, with three terminals U, V, W on the terminal
box at the back and the shaft out of the front. Feed it three phases (from three alternators at
0°, 120°, 240°, a three-phase transformer, or the Three-Phase Drive):

- It turns at the **synchronous speed**, 60 × frequency / pole pairs, less up to 5% slip at full
  load. Set the pole pairs on the value box on the terminal-box end: one pole pair gives 270 rpm at
  4.5 Hz, the speed of the alternator feeding it.
- The **phase sequence** sets the direction: U-V-W forward, U-W-V reverse. Swap two phases, or use
  the drive's reverse, to turn it the other way. With one phase missing or on DC it does not turn.
- It needs about 12 V per hertz per phase for full excitation. Above the hertz its drive holds that
  ratio to (the drive's rated point) it runs in field weakening: it keeps turning at the
  synchronous speed, but the stress it can carry falls with the volts per hertz, so for full torque
  at 60 Hz give the drive a rated point of 720 V at 60 Hz and the input to match. Only with almost
  no field (a twentieth of the ratio) does it stop. The goggles show the excitation.
- Loaded windings draw more current, as Power Grid's motor does. It heats and can burn out.
- Goggles show frequency, sequence, phase voltage and current, pole pairs and synchronous speed.

### Three-Phase Pump and Pump Stage (AC build)

Power Grid's Electric Pump does not take to alternating current: it reads the instantaneous
power of its one resistor every tick, so on AC its speed flickers with the waveform and the
pipe network never settles. The **Three-Phase Pump** is the same pump (same pipe connections,
same placement, same `electricPumpPower` and range config) driven by three star-connected
windings, with a terminal box on top carrying U, V, W and a conduit knockout each side.

- Flow follows the real power the windings take, read as RMS, so it is steady. The **phase
  sequence** sets the direction: U-V-W pushes out of the front, U-W-V pulls into it. With one
  phase missing or on DC it does not pump.
- **Pump Stages** bolt onto the pump's sides: place them in a straight line out of any face square
  to the pump's axis (they take the axis from the pump) and the pump counts them, up to six. Each
  stage puts another winding set in parallel and adds the pump's pressure range again: a pump with
  two stages draws three times the power at the same voltage, pumps the same flow, and pushes it
  three times as far up the pipe. The goggles show the stage count and the range.
- It heats like the motor and can burn out. The windings are 260 ohms a phase at a power factor of
  0.85 (60 Hz), so at 120 V per phase a one-stage pump draws 120 W real and sits at Power Grid's pump speed limit (256, config
  `electricPumpMaxSpeed`, reached at 120 W by `electricPumpPower`); each stage draws another 120 W
  at that voltage. Below 120 V the speed falls with the square of the voltage.
- Recipe: a Three-Phase Motor and a Create fluid pipe, shapeless. A stage is iron plates around a
  copper ingot (makes two).

### Three-Phase Drive (AC build)

A variable frequency drive in the DC VFD's form: floor-mounted, wrench-rotated, with two conduit
knockouts and a Cat6 jack. Three-phase in on L1, L2, L3 (DC across two of them works too); three
phases out on U, V, W.

- Set the **frequency** on the value box on top (whole hertz, 0 to 120) or from a computer.
- Sneak-right-click the drive with an empty hand to type its **ratings**: the rated volts, the
  hertz they are reached at, and the ramp rate; computers set them with `setRated(volts, hz)` and
  `setRamp`, and read them with `getRated`.
- The output holds the **rated volts per hertz** (120 V at 10 Hz by default) up to the rated
  voltage, capped at what the input can supply (about 0.58 × the input line voltage).
- Changes **ramp** at 5 Hz/s by default. Disabling ramps to a stop.
- **Reverse** swaps the phase sequence, so a motor on it runs backwards.
- Whatever real power the output delivers, plus a little idle, is drawn from the input, so a
  weak source sags.

### Clamp Meter

Reads the current in any Power Grid wire that passes through its jaw, without being in the circuit.
Several wires in the jaw are summed.

### Poles: crossarms, cutouts and the hot stick

Overhead gear for the distribution side, all of it taking hanging wire on lugs and none of it
conduit.

**Crossarm.** The timber across the top of a pole. Place it on a pole's side and it bolts to the
pole through a steel plate, running across the face; it falls if the pole goes. Place another
against either end and it continues the arm, as far as you like; an extension falls when the arm
beside it goes. Cutouts, the recloser and Power Plant Grid's insulators and breakers stand on the
block above any arm block, and a pole can placed against an arm hangs from it the way one hangs
from a pole.

**Extension ladder.** For the work the hot stick cannot do from the ground. Hold it, click the
ground where the feet go, then aim at the pole or wall face the top leans on and click; the top
can be well out of arm's reach, two to fifteen blocks up, on the open side of the face, at any
lean you like. Right-click the ladder to step onto it at that height; forward climbs, back descends
and steps off at the feet, forward at the top steps onto whatever is above the support if there
is room, and jumping lets go wherever you are, which is a fall from anywhere high. Sneaking
never gets you off: from the rungs you work cutouts, cans and gang boxes exactly as from the
ground, sneak-clicks included, and the ladder never gets in the way of your clicks while you
are on it. Sneak-click or punch the ladder to take it down; it
falls on its own if the ground under its feet or the block it leans on goes. Sneak-click the air
with the feet chosen to start over.

**A-frame ladders** of two, three and four blocks stand on their own: click the ground and one
stands there facing you, rungs on your side. Climb, let go, take down and lose them the same way
as the extension ladder; there is no stepping off the top.

**Fused cutouts.** The drop-out fuse holders. Three classes, by the holder's insulation: the
**1 kV Cutout** for 480 V and 1 kV lines, the **15 kV Cutout** for 8 kV and 10 kV, the **38 kV
Cutout** for 35 kV. One item is a one-pole holder; click it with another holder of the same class
for a second and a third pole, sneak-click an empty pole to take one off. Each pole has a line lug
on top of its insulator and a load lug at the foot, and a fuse tube hinged between them. The
holder is placed on a pole's side or on top of a crossarm.

**Fuse links** go in the tubes: the K-link sizes, 6, 10, 15, 25, 40, 65, 100, 140 and 200 A, a
paper and that many steps of copper nuggets each. Any link fits any class. A loaded tube hangs
open until closed; closed, it conducts, and the link heats on the breaker curve against its
amps and blows, the tube dropping out. A blown link is pulled and scrapped and another loaded.
Size a link for the load behind it, a can's full-load current and a half for the one on a pole
can.

**The class matters.** An open gap, blown or thrown, that sees more voltage than its class holds
off flashes over: an arc conducts across it with sparks and a crack, and the fault stays on until
the line is killed upstream. A 1 kV holder on a 10 kV line blows once and arcs for ever; use the
class the line wants.

**Working them.** A bare hand on a pole closes or opens its tube and, on a live line, is a shock.
Sneak-click a pole to pull its link. The **Hot Stick** (an iron nugget on two sticks) does the
same from the ground: aim at a pole from up to twelve blocks and right-click. A blown link comes
out, a link held in the other hand goes in, and otherwise the tube opens or closes, with no shock.
Goggles show each pole's link, whether it is closed, open, blown or arcing, and its amps or the
volts across its gap.

**Pole-top switches** are [Create: Power Plant Grid](https://www.curseforge.com/minecraft/mc-mods/create-powerplantgrid)'s
job: its breakers (10, 35, 65 and 100 kV, one to three poles, upright or horizontal) stand on a
breaker shaft over a handle, a solenoid, a servo or a rotary drive, with rated insulators, gauged
conductors and tank transformers to go with them. Since its 0.1.4 that mod crafts its own, by
its own machines; this one only fills in the three items it still leaves out, see *Power Plant
Grid recipes* under Recipes below.

**The recloser** is a pole-mounted three-pole breaker in a tank, hanging wire on its three line
lugs on top and three load lugs underneath. It trips on the breaker curve against its pickup,
set with a wrench on the box on its front, recloses three seconds later, and tries as many shots
as it is set for, a sneaking wrench stepping them from one to four. A fault still there after
the last shot locks it out, red flag up, until a bare hand or the hot stick resets it; five
seconds of holding clean forgets the shots. A bare hand on a closed recloser trips it and holds
it open. Goggles show its state, pickup, shots and each pole's current.

### Line Voltmeter

Two probes (+ / −) with a very high input resistance, so it can hang across anything, including
transmission lines. Reads the voltage of + relative to −.

### Line Ammeter

An in-line shunt: the line runs from its IN terminal to its OUT terminal through a small resistance.
Reads the signed current.

---

### Synchroscope (AC build)

A wall meter for paralleling a machine onto a live bus. Four lugs along its bottom: **Bus** and
**Bus neutral** on the left, **Incoming** and **Incoming neutral** on the right. Feed each pair
from the two sides of the open tie (a switch, a breaker). The needle points straight up when the
incoming is in phase with the bus and turns clockwise when it leads, at the slip frequency; the
face turns green when the slip is under 0.1 Hz, the angle within 10° and the voltages within 5%,
which is the moment to close. Goggles show both frequencies and voltages, the slip and the angle.
Computers see it as `powergrid_synchroscope` with getBusFrequency, getIncomingFrequency,
getBusVoltage, getIncomingVoltage, getSlip, getPhaseAngle and isInSync.

### Creative AC Source (AC build)

A creative-only source: L1, L2 and L3 along the front of its top and a neutral at the back, at
the line-to-neutral voltage and frequency on its two value boxes (the voltage steps through the
mod's nameplate voltages, 120 V to 100 kV; the frequency runs 1 to 120 Hz). Current is unlimited.
It is three-phase by default; sneak-right-click it with an empty hand for split-phase, where L1
and L2 are half a turn apart and L3 repeats L1.

## 7. Cat6 network

The **Cat6 Cable** is a Power Grid wire that carries computer network traffic instead of current.
It is placed with two clicks like any wire and only connects **network jacks**:

- The regulators, Analog I/O Module, Line Voltmeter, Line Ammeter and every transformer have a jack built in (the cyan
  terminal). Ordinary wires refuse it and the Cat6 refuses the electrical terminals.
- The **Network Jack** block is a small wall plate for the computer end. Adjacent ComputerCraft wired
  modems and cables, and OpenComputers cables, join its network.
- The **Network Switch** has eight numbered ports and behaves like the jack otherwise. On a floor it
  faces you, on a wall it mounts as a plate, on a ceiling it hangs. A port lights up while a cable is
  plugged in.
- The **Redstone Port** is a jack that puts out a redstone level 0 to 15, set by the controls
  cabinet on its Cat6 through the tag `RS<number>` (section 20).

Jack to jack hangs a cable; clicking blocks in between lays it along their surfaces. Every port takes
one cable, so fanning out means going through a switch. Cables re-link themselves once a second, so
reloaded chunks and rebuilt networks recover on their own. A cable is good to 90 blocks.

### Cable tray

The **Cable Tray** is a block of galvanized ladder tray, three pixels deep, that lies on whichever
face you place it against: floor, wall or ceiling. Trays join like pipes. Two side by side on the
same surface draw one continuous ladder; a tray with trays on two sides in a line is a straight
run, on two sides round a corner an elbow, on three a T, on four a cross. A tray item clicked on
a tray's end takes that tray's mount, so clicking along a run's end grows it straight along the
same surface, and a tray on its own shows a closed square with rails all round. It is not
electrical and nothing but Cat6 goes in it. Breaking a tray drops every cable lying in it.

Runs turn from one surface onto another at the block corner. A floor tray beside a wall joins a
wall tray in the block above it and draws a riser up the wall to meet it; a ceiling tray does the
same down to a wall tray below. Over an edge there are two ways down. A wall tray hung off a floor
tray's end (placed against the floor tray's own side) joins it through its back and carries on
down. Or place the next tray on the ledge's face itself, the block below and beyond the edge: the
two are diagonal to each other, sharing the block they are mounted on, and they join round the
outer corner with a bend drawn across the edge, as long as the block beyond the edge is open.
Any two trays that touch and whose surfaces meet join; a tray on the floor and one on a wall that
merely sit next to each other do not.

To pull Cat6 through it, start the cable at a jack or a laid run's open end as usual, then click
the tray the cable enters and click the tray it leaves, the same one or any joined to it. The
cable is laid along the blocks to the entry, through every tray between in a free lane, and left
open at the exit for the next click, the far jack or another tray. A tray holds ten cables, five
side by side and five above; an eleventh is refused. An empty hand on a tray says how many lanes
are in use.

---

### Network Switch modes

Sneak-right-click the switch with an empty hand to change its mode:

- **Switch mode** (default): all eight ports are one network. Computers on it see each other's
  components, exactly as if they shared one OpenComputers cable.
- **Relay mode**: each port is its own network. Components stay behind their port; only network
  messages (modem sends and broadcasts) are repeated out of the other ports, hop counted like the
  OpenComputers relay. Use it to keep component sharing off a building's backbone.

ComputerCraft traffic is always shared. Conduit and Cat6 will not land on Power Grid's own wire
connectors or nodes; they need a knockout or a jack.

#### Light sockets take Power Grid's bulbs

A light socket cover is a real fixture now. Right-click it with any of Power Grid's bulbs, the
standard bulb, the LV bulb, a grow lamp or a neon tube, and the bulb goes in; sneak-click with an
empty hand and the bulb comes out before the plate does. The bulb's own physics apply: its filament,
its warm-up, its burnout at too high a voltage, and its light level, drawn with Power Grid's bulb
model in the socket. A socket without a bulb is dark. Light sockets from before this version keep
a standard bulb, since they had a lamp built in.

#### Strip lights

The **Strip Light** is a two-foot section of white channel hung under a ceiling that takes one
Power Grid bulb of any kind and shows it as the pair of fluorescent tubes the channel is made
for, with a knockout on each end cap for 1/2" conduit and L and N behind it. Place it running
the way you look; two in a row along the same axis are the four-foot two-lamp fixture, and any
number in a row wire themselves together, so a run is fed once from either end. Right-click a bulb in, sneak-click
with an empty hand to take it out, and an empty hand opens the readings and splice editor. Like
Power Grid's factory light it throws no light at the fixture itself: the light lands on the
first floor below it, however high the ceiling, at the bulb's own level. It falls when the block
above it goes.

The **HV Light Bulb (277 V)** is the commercial lighting lamp: 60 W at 277 V, Power Grid's bulb
physics in Power Grid's bulb model. On a 120 V circuit it barely glows; on 480 it burns out.

#### The fixture designer

The **Fixture Designer** makes your own lamps: pendants, chandeliers, sconces, table lamps,
can lights and puck lights.
Sneak-right-click it and a design opens: a list of parts on the left, the fixture turning in the
middle, the selected part's numbers on the right. In the middle, drag a part to move it across
the view (Shift-drag moves it in and out), drag empty space to turn the view, scroll to zoom;
the arrow keys and PgUp/PgDn nudge the selected part a pixel, Ctrl with them resizes it, Shift
makes the step four, and Delete removes it. The numbers on the right follow. Parts are
boxes, cones (shades, with a taper), globes, chains, sockets, text and cylinders (round tubes
along their Face, for stems, arms and neon), each placed by pixel in a
five-block cube round the anchor block, which shows as a ghost with the canopy plate and its
knockouts; the anchor is pixels 16 to 32
on every axis (the cube runs from -16 to 64), up is up, and for a wall fixture the wall is the
far face. Every part can be turned about its own centre with the Rx, Ry and Rz degrees under its
size: about X first, then Y, then Z, so a sconce arm leans, a shade tilts, a sign hangs at an
angle. Turned parts are drawn and picked as turned; the block's click shape is the box round them. Each part has a
colour, from the swatches or typed as hex, and a material: matte, metal, glass or glow, and glow
parts light up with the lamp. A **text** part is lettering in the game's font, up to sixteen
characters, drawn on the side of its box that its Face names and scaled to fit. Every text part
is backlit by a hidden lamp holder of its own: the fixture takes one bulb for it as it does for a
socket, the bulb is never seen, and with the glow material the lettering lights while the lamp
is on; a backlit lamp lights nothing but its lettering, so a sign with no open socket gives the
room no light. That is how a business sign is made: a dark cabinet box standing off the wall and glowing
text on its face, nothing else. The **Sconce**, **Lamp**, **Sign**, **Can** (a slim white
downlight, its lamp hidden up in the trim) and **Puck** (a small square-based disc light)
buttons under the part list start a design over from one of those. **Files** at the top right
saves the design under a name on your own computer (`powergrid_modernized/fixtures/` in the game
folder) and loads one back, in any world or on any server, the way PLC programs are kept; Copy
text and Paste text move a design through the clipboard, so one is shared as a block of text.
A design spans two blocks
each way round its anchor, five in all, so a sign is at most five blocks wide; only what falls
inside the anchor block can be clicked. Mount says what holds the fixture up: the block above, the block
behind, or the block below. The small grid by the name is where the **junction box** (the canopy
with its knockouts) sits on that face: nine positions, four pixels apart, the middle one by
default; the ghost in the preview moves with it, so a sconce's arm or a sign's cabinet can meet
the box wherever it is. The **Canopy** field beside the grid is the canopy plate's colour, hex
like a part's; right-click a swatch to give the canopy that colour. Name it, and press **Build**: a **Fixture Blank** from your inventory
becomes a **Custom Fixture** item carrying the design, as many as you like. **Done** keeps the
design on the designer.

A placed fixture draws itself round its anchor block on a canopy plate at its mount, where the
design put its box (a floor
fixture has no plate: its design supplies the base, and its knockouts lie flat on the floor at
the base's edges), with three knockouts: one on the mounting face itself (top for a ceiling fixture, back for a
wall one, bottom for a floor one), for what comes through the block it hangs from: a gang box set
into that block wires the fixture to itself with two leads (see *Gang boxes*, the usual way to
feed a ceiling light), and a chaseway sleeve ending behind the knockout gets a nipple to it on its
own, so a run into the sleeve's far end pulls straight through. The other two knockouts are one
on each of two sides of the canopy for runs along the surface, left and right of a ceiling or
floor fixture, above and below a wall one. L and N are behind them. Every socket takes the same lamp: right-click with a stack of bulbs and one goes in each
socket; sneak-click with an empty hand to take them out; an empty hand opens the readings and
splice editor, and an empty hand anywhere else on the fixture is its pull chain, switching it off
and on. A **power cord** plugs into a fixture wherever you click it, which is how a table lamp
reaches a receptacle instead of being fed by conduit. Pick block on a placed fixture gives its
item with the design on. The fixture lights its block at the bulb's level and, like a strip light, keeps a
glow on the first floor below its lowest lamp while lit, so a pendant lights the room from the
floor up as well as from the ceiling down. Break it and it comes back as
its item with the design on it. Sneak-right-click a placed fixture with the designer to copy its
design. A built fixture in hand opens its own design the same way: sneak-right-click it, in the
air or against a block, and the designer opens on it; Done writes the changes back onto that
fixture (every fixture in the stack), and Build makes another from a blank.

Conduit runs leave and enter every knockout straight and on centre, bend through a real elbow at every corner, and end in a connector the tube's own size where they enter a knockout.

### Strut channel

**Strut Channel** (five iron plates for six) is a 3 px rail on any face, running along one axis, with
clamp slots along it, each marked by a strap in the colour of the size it takes. Sneak and click the
strut with an empty hand to cycle the slot pattern: six 2" at a breaker panel's six positions, which
is the default and lines up with a wire trough too, four 3", two 4", or eight for 1/2" and 3/4".
Click a strut with another strut to **stack** it: a second rail eight pixels out, on a post, holds a
second row of runs in front of the first, so one column of strut carries an inner rack against the
wall and an outer rack in front. A conduit click lands on whichever rail is nearer the click. Click
again and the lower rail comes away, leaving the raised rail alone; again returns it to a single.
A double drops both struts when broken. Placed on a floor or ceiling it runs the way you face; on a wall it stands
upright, or runs along the wall if you sneak while placing. It has no terminals and carries no
power: it is what conduit clips to. Start a run at a knockout, then click the strut where the run
should clip, and the run goes there in straight legs with no path finding, across the strut first
and along it last, sitting in the clamp at the tube's own height. Click the next strut, and the
next, then close on a knockout; the run stays one piece over every strut. Parallel runs take the
clamps side by side, so a rack of conduit comes out straight and evenly spaced.

Knockouts are flat marks in the trade-size colour now, not boxes standing off the body; the
clickable hubs are where they always were, shown while conduit is in hand.

### Conduit Bender

The **Conduit Bender** (an iron plate over two iron ingots on the diagonal) reshapes a run after it
is laid, in two taps. Tap a leg to grab it: the leg under your crosshair is outlined while you hold
the bender, and the grabbed leg stays outlined with a marker at the grab point. Then tap a block
face where the leg should go. It slides so the tube rests on that face, where the click landed
along it, on the pixel grid; a green outline shows where it will land before you tap. The legs
either side grow or shrink to follow; a leg that shrinks to nothing goes and its two corners
become one, and a push across a neighbour that runs on another axis puts in a new leg and a new
corner, so a kick or a saddle around a beam is a grab and a tap. With a leg grabbed, the scroll
wheel holds it off the face by up to sixteen pixels. Sticks come out of your inventory as the run
grows and go back as it shrinks, and the wires inside follow the new path. The stubs into the
knockouts never move: bend the leg after them. Tap the grabbed leg again, or sneak-use in the air,
to let go.

**Offsets.** A short jog between two legs that run the same way is an offset, drawn as one smooth
S. To move it along the run, tap the jog itself, or either long leg within three pixels of it: the
whole offset is grabbed and outlined. Then tap a face, and the offset slides to where the click
landed along the run, the leg before it growing and the leg after it shrinking by the same amount,
as far as the legs and the knockout stubs allow.

**Diagonals.** With a leg grabbed, tap a point on another leg of the same run instead of a face:
the tube is drawn straight between the two points, a diagonal in place of the corners between. The
legs underneath stay as laid, so the hitbox follows the corners. Tap a diagonal to grab it; then a
tap on a leg moves the diagonal's nearer end there, and a tap on the diagonal itself pulls that end
back to the tap. Sneak-click a diagonal to take it out. Bending or cutting a run drops its
diagonals.

**Cutting.** Sneak-click any other leg to cut the run there into two runs, each open at the cut, a
cut within two pixels of a corner made at the corner; the wires pulled through it come out and
drop. A mistake costs the bad piece, which the wire cutters take, not the whole run.

### Gang boxes

**In the wall.** A gang box can be set into a wall instead of hung on it: sneak-right-click a
plain solid block with the box in hand and that block becomes the box, still looking, sounding and
dropping like the wall it was, with the plate flush on the face you clicked and the body and
knockouts inside. The knockouts cannot be seen or clicked, so conduit clicked anywhere on the
plate takes the free one nearest the click: the upper half of the plate for the knockout above,
the lower half for the one below, the ends for the side ones of a 3-gang; the preview shows which.
Conduit bent from one of its knockouts to any other knockout is laid concealed
through the wall (see *Wiring inside the walls*), and a chase whose sleeve ends in the block
beside it links to it on its own, so a wall of receptacles and switches shows nothing but plates.
Wire in hand on the box pulls into the run on the knockout nearest the click (upper half of the
plate for the one above, lower for the one below, as when laying it); wire cutters there pull the
last wire back out of that run, then the empty run, and sneaking with them take the run out at
once. A box set into a
ceiling is a **fixture box**: hang a custom fixture from it and within a second or two the box
wires the fixture itself, a short nipple from a knockout of its own behind the plate, kept for
this so the box's real knockouts stay free for the runs in and out, to the fixture's mount
knockout with a black and a white lead pulled through and spliced to L and N at the fixture, so in the box's
splice editor the fixture's two leads sit beside the circuit's wires waiting to be spliced to
them. The same for a wall sconce hung from a box in the wall. Everything below works
the same set in or hung on;
breaking it gives the wall block back with the box.

The **Gang Box** comes in 1-, 2-, 3- and 4-gang sizes, four pixels a gang, and takes devices as
items: a **Single-Pole Switch**, a **3-Way Switch**, a **4-Way Switch**, a **Push Button**, a
**Duplex Receptacle**, a **Blank Insert**, and the rotary switches of the fire and HVAC sections
below: a **Rotary Isolator** (two gangs wide, four poles: Line and Load L1, L2, L3 and N, OFF
and ON) and a **Rotary Changeover** (three gangs wide, four poles, 1 - OFF - 2: the Load fed from
Source 1, neither, or Source 2; a click turns the knob on a position). A wide device's points
run on into the gangs it covers, so the editor shows all of them under its first gang. Mount it like the conduit switch, on any face and
turned with a wrench; a knockout above and one below every gang, and on the 3-gang at the sides
too. Right-click a
gang with a device to fit it, sneak-click the device with an empty hand to take it out, click a
switch to flip it or a button to press it (it lets go after half a second).

Nothing lands by itself. Sneak-click an empty gang or the plate for the splice screen: every device
shows its points by gang, Line and Load for a switch or button, Common and the two Travellers for a
3-way, In A, In B, Out A and Out B for a 4-way (straight or crossed), Line and Neutral for a
receptacle, and you splice the run's conductors to them. A power cord plugs into the first receptacle in
the box; a box without one takes no cord.

**Weatherproof covers.** Two die-cast covers go over fitted devices for outdoor boxes. The
**Weatherproof Receptacle Cover** (an iron plate, a nugget and a slime ball for the gasket)
right-clicked on a receptacle gang hoods it, hinged at the top; the hood swings up while a cord is
plugged in and shuts when it comes out. The **Weatherproof Switch Cover** (an iron plate, a nugget
and a lever) goes over a single-pole, 3-way or 4-way switch and puts a lever through the plate, up
for on and down for off; clicking it still flips the switch. Sneak-click a covered gang to take
the cover off; the device comes out on the next sneak-click.

**Padlocks and keys.** A **Padlock** (an iron ingot and two nuggets) right-clicked on a covered
gang hangs on the cover's tab and puts that gang out of use for everyone, you included: nobody
flips the switch, plugs or unplugs a cord, takes the cover or the device out, changes the gang's
splices, or wrenches, picks up or breaks the box. A padlocked hood stays shut over a plugged cord.
Every padlock is stamped with a serial number when crafted, shown on the item and in goggles, and
keeps it for good. Any **Key** (three iron nuggets in a column, makes two) right-clicked on the
padlocked gang takes the padlock off, the same numbered lock coming back. A creative player can
still break a locked box, which drops everything in it.

The Conduit Switch, Conduit Socket, Conduit Button and 3-Way Conduit Switch blocks stay for
builds that have them; each crafts into its gang device.

### Conduit button and 3-way switch

- **Conduit Button** (nuggets and a stone button): the conduit switch that lets go. Click it and its
  contact closes for half a second, then opens by itself; its run, landing and splice screen are the
  switch's. For a lamp pulsed from more than one place, a bell, or a PLC rising-edge block.
- **3-Way Conduit Switch** (nuggets and three levers): a common and two travellers. Put one at each
  door with the two travellers running between them, the common of one on the line and the common
  of the other on the load, and either switch lights the hall. The first three wires pulled through
  its run land on common, traveller A and traveller B, so pull them in the same order at both ends;
  the splice screen moves any of them. Goggles say which traveller the common is on.

### PLC: time of day and redstone in

- The **Time of day** block (I/O group) has no inputs and three outputs: the day tick (0 to 23999),
  the hour (6 at sunrise, 18 at sunset, 0 at midnight) and Day, 1 while the sun is up. Compare the
  hour, or feed Day through Not into the lights.
- A **Redstone Port** also reads: whatever redstone its neighbours put on it is the tag `RI<n>`, 0 to
  15, next to the `RS<n>` it puts out. A daylight sensor, pressure plate or lever against the port is
  a PLC input. A port that puts out a level reads its own signal back through anything it powers, so
  keep an input port's output at 0.

## Ponder

Hold **W** over a breaker panel, a radio or an antenna in any inventory for a Ponder scene of it,
Create's in-game tour. The index (Ponder's book on the main menu or from a scene) has two pages
for this mod, Power Distribution and Radio Links. More scenes arrive with each release; the user
guide stays the full reference.

### Radio links

Cat6 across the air. A **Radio** is the indoor unit: a small box with a line and a neutral (50 W
at 120 V), a Cat6 jack, a 1" conduit knockout on top (bare hand opens its splice editor) and a
coax port beside it. What it does is decided by the antenna at the far
end of its **Coax Cable**:

| Antenna | Makes the radio | Reach | Beam |
| --- | --- | --- | --- |
| **Dish Antenna** | one end of a point-to-point link | 2000 blocks | 1°, both dishes must be aimed at each other |
| **Sector Antenna** | a base station | 1000 blocks at 120°, further the narrower the beam (2000 at 30°, 816 at 180°) | aimed, 30° to 180° wide (120° by default) |
| **Omni Antenna** | a client that roams between base stations | 500 blocks | all directions |

- **Coax** hangs port to port like a wire, radio to antenna, up to 64 blocks a span. It costs reach:
  the full reach up to 16 blocks of coax on the run, half at 64, less beyond, so keep the hut at the
  foot of the tower. Sneak-right-click with the coil in hand to drop a pending end.
- **Cable Hanger**: a bracket with eight clips that mounts on any face. Each clip is a pass-through
  with a port on either side, so coax lands on one side and leaves by the other and eight lines run
  up one tower leg in a single column. Cat6 clips on the same way (the two sides of a clip are one
  network node, like a switch's ports). Goggles list what each clip carries.
- **Link IDs** instead of channels. Sneak-click a radio with an empty hand and type one. Two dishes
  with the same ID pair up; if more share it, each takes the nearest that is aimed back at it.
  Sector and omni radios with the same ID are one **carrier**: an omni joins the nearest sector of
  its carrier that covers it and has a seat (16 per sector), and a car driving past another
  carrier's towers never touches them.
- **Mounting**: an antenna placed on top of a block stands on a mast; placed against the side of
  a block it hangs off a bracket, facing out from the wall; placed under a block it hangs from a
  mast. The coax port is on the mast or the arm.
- **Aiming**: sneak-click a dish or sector antenna with an empty hand for its azimuth (compass
  degrees, 0 north, 90 east), elevation (negative is downtilt) and, for a sector, its beamwidth, to a
  tenth of a degree. The dish or panel turns on its mount to show where it points.
- **Alignment Scope** (a spyglass, a comparator and an iron nugget): the installer's boresight.
  Click it on one antenna, walk to the other and click it on that one, and both are sighted in on
  each other, azimuth and elevation to a tenth of a degree (a sector keeps its downtilt). Sneak-click
  a single dish with it and it is sighted in on the nearest dish with its radio's link ID; sneak-click
  the air to put it away.
- **Mode**: the radio's screen also takes a mode, **bridge** or **relay**. Bridge, the default, joins
  the two jacks' networks outright, so OpenComputers components and CC: Tweaked peripherals on one
  side are visible on the other. Relay keeps the networks apart and repeats only network messages
  (modem packets) across the link, hop counted, the way an OpenComputers Relay or a chain of
  switches in relay mode does. Either end set to relay makes the link a relay. Computers read and
  set it with `getMode()` / `setMode("relay")`.
- **Cell Card** (paper, a comparator and a gold nugget): a SIM for a computer. Right-click a radio
  with it to take that radio's link ID as the carrier; sneak-click the air to switch it between relay
  (the default) and bridge. In an OpenComputers card slot, a case, server, tablet, robot or drone, it
  is the `cell_card` component: once a second it joins the nearest sector of its carrier that covers
  the machine within the omni reach, with a seat free, and hands over as the machine moves; it raises
  the `cell_link` signal with true or false, and offers `getCarrier`, `setCarrier`, `getMode`,
  `setMode`, `isConnected` and `getTower`. Crafted onto a CC: Tweaked pocket computer it is a `modem`
  on the back whose packets travel through the carrier's towers and their relays, so `rednet` works
  from anywhere in coverage; it also answers `getCarrier`, `setCarrier`, `isConnected` and `getTower`,
  and raises `cell_link`. A card takes one of the sector's seats like an omni does.
- **Survey**: sneak-click any antenna with the scope and its coverage is drawn in the world for a
  minute, and stays drawn wherever you walk or fly, so you can ride out to the edge and see where it
  falls. A sector is a cage of lines: its beam edges, its aim (yellow) and its 45° up and down limits,
  with arcs at each quarter of its reach and a bright one at the edge. A dish is its 1° cone, an omni a
  ring at its reach. Reach is the radio's real reach through that coax run; a dead radio is drawn at
  the configured reach. Lines hide behind terrain, which is the point: a hill in the cage shadows what
  is behind it only if line of sight is on. Sneak-click the air to clear it. Goggles on the antenna show the bearing and elevation to its partner, or to the
  nearest same-ID dish when it has none, and how many degrees off axis you are, so you dial it in
  like a signal meter. A dish starts out aimed the way it was placed.
- A joined pair's jacks are connected exactly as a Cat6 cable would connect them: OpenComputers
  networks merge, CC: Tweaked wired networks merge, components and peripherals appear on both ends.
  A radio that loses power, its antenna, its ID or its partner drops the join; an omni on a moving
  body hands over between sectors as it goes.
- Antennas take their position from the body they stand on, so a dish or a whip on a crane or a
  ship keeps its links; the body's rotation is not followed, so a dish on something that turns
  keeps pointing the way it was placed. Cell antennas do not care, which is what they are for.
- Both ends must be in loaded chunks for a link to carry traffic, the same as a Cat6 cable to a far
  chunk.
- Config section `radio`: every reach, the dish beam, seats per sector, the coax lengths, and
  `line_of_sight`, off by default, which makes blocks between two antennas break the link.
- Computers see a radio as `powergrid_radio`: `getLinkId()`, `setLinkId(id)`, `getRole()`, `isUp()`,
  `isLinked()`, `getAntenna()` (kind, coax, range, azimuth, elevation, beamwidth) and `getPeers()`
  (id, position, distance, off-axis). OpenComputers gets the signal `radio_link` with the peer count
  when it changes.

### Wireless metering

Smart meters. A **Meter Antenna** is a module: right-click a CT cabinet with it and the cabinet
grows a small radio box and whip on its door and reports over the air from then on, nothing to
wire. Click the fitted cabinet with another module for its screen, a **meter ID** and a
**utility**; sneak-click it with the module in hand to take the fitted one out.
Every ten seconds, while it has power and its chunk is ticking, it files the cabinet's four
channels (volts, amps, watts, power factor and the cumulative watt-hours) with the time and its
position. A **Meter Collector** is the radio's box with a utility of its own; through the antenna
on its coax it hears every meter antenna of that utility within 2000 blocks of the antenna, less
what the coax costs, and keeps their last report.

- It is store and forward, like the real thing: a meter in an unloaded chunk shows its last report
  and how old it is instead of going blank, and its energy only counts while the chunk is loaded,
  as the cabinet's own counter does. Several collectors can hear one meter; two utilities can meter
  one town.
- The collector keeps no billing state. Computers read it as `powergrid_collector`: `getMeters()`
  is every meter heard, nearest first, each with `id`, `utility`, `x`, `y`, `z`, `time`, `age`
  (seconds), `totalPower`, `totalEnergy` and per-channel tables `voltage`, `current`, `power`,
  `powerFactor`, `energy`; `getMeter(id)` one of them; `getMeterCount()`, `getRange()`,
  `getUtility()`, `setUtility(id)`. A new report raises the event (CC) or signal (OC)
  `meter_report` with the meter's ID, total watts and total watt-hours. Billing is a Lua program's
  job from there.
- Config: `meter_range` and `meter_report_seconds` under `radio`.

## 8. Computer integration

### ComputerCraft

Each device is a wired peripheral on the Cat6 network. Its name is `<type>_<x>_<y>_<z>` with negative
coordinates prefixed by `n`, so `peripheral.find("powergrid_vfd")` or
`peripheral.wrap("powergrid_vfd_12_64_n5")` both work from any computer on the run.

**powergrid_vfd** (both Digital Voltage Regulators)

| Method | Meaning |
| --- | --- |
| `setVoltage(volts)` | Output setpoint, up to the unit's rating either way |
| `getVoltage()` | Setpoint |
| `setCurrentLimit(amps)` | 0 to 3 |
| `getCurrentLimit()` | |
| `setEnabled(bool)` / `isEnabled()` | |
| `getOutputVoltage()` / `getOutputCurrent()` | Measured output |
| `getInputVoltage()` / `getInputCurrent()` | Measured input |
| `getPower()` | Output power in W |
| `getLimits()` | Maximum voltage and current of this unit |
| `getStatus()` | Why the output is what it is: `ok`, `disabled`, `no_input`, `reversed`, `setpoint_zero`, `input_low`, `current_limit`, `input_sag`, `braking` |

**powergrid_transformer** (legs are 1 to the leg count; taps are −4 to 4)

| Method | Meaning |
| --- | --- |
| `getNameplate()` / `getRatedVa()` | "10 kV / 480 V" and the rating in VA |
| `getTier()` | 1 manual taps, 2 drive moves the HV tap dead, 3 on-load tap changer |
| `getHvTap()` / `getLvTap()` | Present taps |
| `getHvVoltage()` / `getLvVoltage()` | Nominal volts at the present taps |
| `getLegCount()` | Low-side legs metered |
| `getVoltage(leg)` / `getCurrent(leg)` | Measured on that low-side leg |
| `getTemperature()` | Winding temperature |
| `isCutoutOpen()` / `areFusesBlown()` | Pole can cutouts |
| `getHvTapTarget()` / `setHvTapTarget(tap)` | Where a Tap Changer Drive on the tank moves the HV tap |
| `getTapStatus()` | Last drive step: `ok`, `at_target`, `live`, `no_drive`, `idle` |

**powergrid_analog_io** (channels are 1 to 4)

| Method | Meaning |
| --- | --- |
| `setOutput(channel, volts)` | −24 to 24 |
| `getOutput(channel)` | Commanded voltage |
| `getOutputCurrent(channel)` | |
| `getInput(channel)` | Sensed voltage relative to Common |
| `getInputs()` / `getOutputs()` | Tables indexed 1 to 4 |
| `getRange()` | 24 |
| `getChannels()` | 4 |

**powergrid_ct_cabinet** (channels are 1 to 4, energy in watt-hours)

| Method | Meaning |
| --- | --- |
| `getChannels()` | 4 |
| `getVoltage(channel)` / `getCurrent(channel)` / `getPower(channel)` | Live readings (RMS and real power) |
| `getPowerFactor(channel)` | Real over apparent power; 1 on direct current |
| `getEnergy(channel)` | Accumulated Wh |
| `getTotalPower()` / `getTotalEnergy()` | Summed over channels |
| `getReadings()` | Table 1..4 of {voltage, current, power, powerFactor, energy} |
| `resetEnergy()` | Zero the counters |

**powergrid_three_phase_drive** (AC build)

| Method | Meaning |
| --- | --- |
| `setFrequency(hz)` / `getFrequency()` | Commanded frequency; a negative value hands control back to the value box |
| `getOutputFrequency()` | Frequency the output is running at, following the ramp |
| `setRatedVoltage(v)` / `setRatedFrequency(hz)` | The volts-per-hertz base (120 V at 10 Hz by default) |
| `setRampRate(hzPerSecond)` | Acceleration and deceleration |
| `setEnabled(bool)` / `setReversed(bool)` | Run or coast to a stop; swap the phase sequence |
| `getOutputVoltage()` / `getOutputCurrent()` / `getInputVoltage()` / `getInputCurrent()` / `getPower()` | Live readings, RMS |

**powergrid_three_phase_motor** (AC build; from an adjacent modem): `getFrequency()`, `getVoltage()`,
`getCurrent()`, `getSequence()` (1, -1 or 0), `getSpeed()`, `getSynchronousSpeed()`, `getPolePairs()`.

**powergrid_clamp_meter**: `getCurrent()`, `isClamped()`, `getWireCount()`.

**powergrid_ammeter**: `getCurrent()` (signed, IN to OUT), `getPower()` (shunt loss).

**powergrid_voltmeter**: `getVoltage()`.

**powergrid_fire_alarm** (the fire alarm panel, over its Cat6 jack)

| Method | Meaning |
| --- | --- |
| `getState()` | `normal`, `alarm` or `trouble` |
| `isInAlarm()` / `isPowered()` / `isSilenced()` / `isDrill()` | The panel's lights |
| `getStatus()` | All of that plus feedVoltage, loopCurrent, notificationCurrent, loopOpen, notificationOpen, devices |
| `getDevices()` / `getDevice(address)` | Every device by loop address: address, kind, label, status, tripped, zone, zoneName, x, y, z |
| `getZones()` / `getZone(n)` / `isZoneInAlarm(n)` | Every zone with a name or a device: zone, name, devices, alarm |
| `silence()` / `reset()` / `drill(on)` | The operator's keys; `reset()` is false while a device still holds the loop |

Events: `fire_alarm` (state, alarm, silenced, drill, powered) when any of those change, and
`fire_device` (address, status, kind, label, zone) when a device's status does. Zones and names
are set at the panel; a computer reads them. The PLC's FA tags work the same panel alongside.

### OpenComputers

The same devices are components with the same names (`powergrid_vfd`, `powergrid_analog_io`,
`powergrid_clamp_meter`, `powergrid_ammeter`, `powergrid_voltmeter`, `powergrid_ct_cabinet`, `powergrid_transformer`,
`powergrid_gear_cell`, `powergrid_switchgear`) reachable over the Cat6
network from an OpenComputers cable next to a jack or switch. `component.doc` on any method prints
its signature. Methods match the ComputerCraft ones, plus:

- **Analog I/O**: `getAppliedOutput(channel)` is the voltage actually applied after current
  limiting; `setChangeThreshold(volts)` makes the module push an `analog_change` signal when an input
  moves by more than that (0 disables).
- **Clamp meter and ammeter**: `setChangeThreshold(amps)` for a `current_change` signal.
- **Voltmeter**: `setChangeThreshold(volts)` for a `voltage_change` signal.
- **CT cabinet**: `setChangeThreshold(watts)` for a `power_change` signal on total power.
- **Three-phase drive** and **motor**: the same methods as their ComputerCraft peripherals, as components
  `powergrid_three_phase_drive` and `powergrid_three_phase_motor`.
- **Fire alarm panel**: component `powergrid_fire_alarm` with the same methods, and the signals
  `fire_alarm` and `fire_device`.

When OpenComputers is present, Power Grid's own blocks also become read-only components for an
adapter placed next to them:

| Block | Component | Methods |
| --- | --- | --- |
| Voltage / current / power gauge | `powergrid_voltage_gauge`, `powergrid_current_gauge`, `powergrid_power_gauge` | `getValue()`, `getMaxRange()`, `getRangePercentage()`, `getVoltage()`, `getCurrent()` |
| Energy meter | `powergrid_energy_meter` | `getEnergy()` |
| Battery (single or multiblock) | `powergrid_battery` | `getEnergy()`, `getCapacity()`, `getChargePercentage()`, `getPower()` |
| Any other electrical block | its own name | `getTerminalCount()`, `getTerminalVoltage(index)`, `getTerminalVoltages()` |

---

## 9. Quick recipes

| Item | Recipe |
| --- | --- |
| Conduit (8) | iron nuggets / ingots over copper wire; 1" adds a second row of ingots; bigger sizes ring copper wire with iron ingots, then iron blocks |
| THHN wire (8) | shapeless: dried kelp with copper nuggets (14, 12, 10 AWG), copper ingots (8 AWG to 4/0) or copper blocks (250 kcmil and up) |
| Conduit Box (2) | ring of eight iron nuggets |
| Conduit Bender | an iron plate top right, two iron ingots down the diagonal |
| Blank Cover Plate (2) | an iron plate |
| Weatherproof Receptacle Cover | shapeless: an iron plate, an iron nugget and a slime ball |
| Weatherproof Switch Cover | shapeless: an iron plate, an iron nugget and a lever |
| Padlock | shapeless: an iron ingot and two iron nuggets |
| Utility Lock | shapeless: an iron ingot, an iron nugget and a copper nugget |
| Key (2) | three iron nuggets in a column |
| Condenser | iron plates round a propeller, copper ingots and wire |
| Air Handler | iron plates round a propeller, copper ingots and iron bars |
| Liquid Line (4) | three copper nuggets in a row |
| Suction Line (4) | three copper nuggets over three black wool |
| Thermostat | shapeless: an iron nugget, a comparator and a paper |
| Crossarm (2) | three planks over an iron nugget |
| 1 kV / 15 kV / 38 kV Cutout | shapeless: an iron plate, terracotta (plain, brown, light blue) and one, two or three copper nuggets |
| Fuse Link (2) | shapeless: a paper and one to eight copper nuggets, one per size from 6 A to 140 A; a paper and a copper ingot for 200 A |
| Hot Stick | an iron nugget over two sticks |
| Extension Ladder | iron plates in a ladder: two columns with three rungs |
| Cable Tray (8) | iron nuggets in two rows with iron ingots between them |
| Strip Light (2) | iron plates over Power Grid wire either side of an iron nugget |
| HV Light Bulb (277 V) | shapeless: a light bulb, glass and a copper nugget |
| Fixture Designer | paper round black dye, redstone at the bottom |
| Fixture Blank (2) | iron plates at the top corners, Power Grid wire either side of an iron nugget |
| 2 m A-Frame Ladder | iron plates in an A: one, then two apart, then three |
| 3 m, 4 m A-Frame Ladder | shapeless: the ladder a metre shorter and two iron plates |
| Recloser | copper ingots either side of a 3-pole 200 A breaker, iron plates round redstone, iron ingots below |
| Node Cover Plate | a blank cover plate and pins, shapeless |
| Pull Box | ring of eight iron plates |
| Conduit Switch (2) | iron nugget, lever, iron nugget over an iron nugget |
| Disconnect | iron plates around a lever, a copper ingot below it |
| Conduit Socket (2) | iron nugget, copper nugget, iron nugget over an iron nugget |
| Breaker Panel 200 A | iron plates and copper plates around a conductive casing, heavy wire connector at the bottom |
| Breaker Panel 400 A / 800 A | the smaller panel surrounded by copper and brass plates / brass and iron |
| Breaker frames | a column of iron, redstone, copper: ingots for the 1-50 A frame (makes two), plates for 51-200 A, double-width plates for 201-400 A, double-width blocks for 401-800 A |
| Breaker Blank (4) | two iron nuggets |
| Breaker Lockout | an iron ingot ringed by five nuggets |
| CT Cabinet | pins, comparator, pins / iron plate, conductive casing, iron plate / copper wire, iron plate, copper wire |
| Split-phase / three-phase panels | the single-lug panel of the same rating with heavy wire connectors either side and a copper plate (two for three-phase) below |
| 2-pole / 3-pole breakers | two or three single-pole breakers of one frame and an iron nugget, shapeless |
| Copper Bus Bar (4) | three copper blocks in a row |
| Switchgear Section | bus bars either side of a 400 A three-phase panel, iron plates above and a network jack below, a bus bar top centre |
| Transformers | copper coils either side of a transformer core, bigger housings with more of each; iron plates for cans and cabinets, smooth stone under the tanks |
| Tap Changer Drive | a shaft between iron plates, a large cogwheel between two cogwheels, iron plates below |

### Power Plant Grid recipes

Create: Power Plant Grid 0.1.4 and later crafts its own items by its own machines: porcelain is
fired, wire is drawn from rods, coils are wound, insulator strings and breakers are assembled.
Look them up in the recipe book. Three of its items still have no recipe there, and this mod
supplies those while that mod is installed:

| Item | Recipe |
| --- | --- |
| Synchroscope | two voltage gauges, a compass and an iron plate |
| Alternator Clutch | a generator clutch, a cogwheel and an iron plate |
| Alternator Terminals | three heavy wire connectors over iron plates either side of a conductive casing |

Power Plant Grid builds before 0.1.4 shipped no recipes at all; this mod supplied them up to its
0.99.2, so pair an old Power Plant Grid with that or update both.

Look the rest up in the recipe book; every recipe unlocks from its main ingredient.

## 10. Real life components

### The electrical inspector

Any right-click, placement, pull or splice on an electrical block counts as electrical work. While
you have worked in the last five minutes there is a small chance every second (one visit per ten
minutes of work on average) that the **Electrical Inspector** spawns twelve to twenty blocks away
and walks over. He goes to the last block you touched, looks it over with a "Hmmmm", then asks for
your **Electrical License**. Having it in your inventory is not enough; he has to see it:

- **Drop the card** (Q) on the ground near him, or right-click him with it. He walks over, picks it
  up, reads it for a couple of seconds, says "All in order" and tosses it back to you. Pick it up
  again.
- Nothing within twelve seconds: he pulls a knife and stabs you for twenty seconds, or until you
  drop the card, run more than thirty blocks, or kill him.
- **Bribe**: right-click him with eight emeralds while he is asking or stabbing and he pockets them
  and leaves.
- **The code**: a license is not the end of it. While he reads the card he looks over the blocks
  around the one you were working on, and a breaker panel with nothing spliced or wired to its
  Ground point, or a switchgear lug block with no ground bar bonded to it, fails: he says what is
  wrong, hands the card back and leaves without the "All in order". No knife for that; just bond
  the ground before he comes round again.

He is never sent after creative or spectator players and never within ten minutes of the last
visit, and he gives up if he cannot reach you in four minutes. But an inspector who is already
about, whether he came from a spawn egg or is on his way out from someone else's inspection, asks
**anyone** who does electrical work within sixteen blocks of him, creative players included. If he
dies holding a card, it drops.

All of this is configurable in `config/powergrid_modernized-common.toml`: the spawn odds (`0`
turns visits off), the cooldown, the work window, the bribe, the notice range, the training
center's village weight, the scrap chance and whether push brooms spawn naturally.

### Electrical License

Not craftable and not tradeable. Every village generated after the mod was installed has an
**Electrical Training Center**, a stone-brick schoolhouse with yellow trim and a lightning rod on
the roof, standing a few blocks east of the village's well or meeting point (the mod wraps every
vanilla village centre so the school comes with it). More can appear among the houses. Its chest
always holds one license plus some wire, scrap, books and the odd emerald.

Villages that existed before the mod was installed, or before this version, never get one: world
generation only touches new chunks. To find one, use `/locate structure minecraft:village_plains`
(or `_desert`, `_savanna`, `_snowy`, `_taiga`) and go to one you have not visited, or generate a
fresh village where you stand with `/place structure minecraft:village_plains`. To check the
building itself loads, `/place template powergrid_modernized:village/training_center` places it
at your feet. The server log line "Electrical Training Center: beside the centre of 5 village
types" on world load confirms the pools were patched. Both can be turned off in the config:
`training_center_at_center` and `training_center_weight`.

### Copper scrap

Pulling a wire into a conduit run, or toggling or landing a splice, has a one-in-eight chance of
giving you **Copper Scrap**. Toolsmiths, armorers and weaponsmiths buy eight for an emerald from
their first trade level. The training center chest has some too.

### The push broom

The **Push Broom** is a hostile mob that spawns at night anywhere in the overworld (weight 20, in
groups of one or two). It hops toward the nearest player and sweeps for three damage. Sixteen
health; drops up to two sticks and, one time in four, a copper scrap. Both new mobs have spawn eggs
in the creative tab.

## 11. Cable chain

Create Aeronautics bodies (a gantry trolley, a crane, a vehicle) are Sable sub-levels: their blocks
live elsewhere and are drawn where the body is. Power Grid's hanging wires already understand that
and re-project their ends every tick, so a plain wire to a body follows it. The cable chain does the
same for a whole raceway.

- **Cable Chain Anchor**: a pull box with a **4" knockout** on one side, the **chain post** on the
  front, studs **L1, L2, L3, N** on the back edge and a **Cat6 jack** on the side. Mount one on the
  structure and one on the body. Run conduit to the knockout, or land wire on the studs.
- **Cable Chain** (crafted from chain and iron plates, four per craft, two metres each): click the
  structure anchor first, then the body anchor. A 4" run now hangs between the posts, and a Cat6
  pair is carried inside it between the two anchors; both jacks stay free for your own cables.
- **Pull wire** through it exactly as through conduit: click the chain with THHN. Same fill rules
  as a 4" raceway. Click near the fixed anchor; that part of the chain never moves.
- **Splice** in each anchor with an empty hand: the chain's conductors, the knockout's conductors
  and the four studs are all points in the editor, like the two hubs of a pull box.
- The run is cut two links longer than the distance when you string it; goggles on an anchor say
  how far it can stretch. Stretch it further and it snaps, dropping the links and the pulled wire.
- **Too short?** Click the chain with more Cable Chain items: one link per click, the whole stack
  when sneaking, up to the configured longest run plus the slack. The links come back when the chain
  is taken down.
- Wire cutters sneak-click takes the chain down; breaking either anchor does too. Conduit cannot
  tee into the chain.
- The longest run is `max_length` under `cable_chain` in the config (32 m by default).

Assemble the body first and string the chain afterwards: Power Grid moves or cuts wires when
blocks are assembled into a body, and the chain is no exception.

Cat6 laid along a body's blocks, conduit runs on it and the conductors pulled through them ride
with the body: the mod moves each such entity to where the body shows it and asks Sable to carry it
from then on. Only the body's position is followed, not its rotation, which suits a trolley on a
straight runway. Hanging wires and Cat6 strung between two jacks on the same body were already
handled by Power Grid.

## 12. Conductor rail

The alternative to the cable chain for long runways, modelled on crane conductor bar systems.

- **Conductor Rail**: four insulated bars on a bracket. Mounts on any face and turns four ways like
  the devices. Lay blocks end to end (or around corners, touching) along the runway; the run is
  every rail block that touches another.
- **Rail Feed Box**: put one anywhere in the run (bars run out of both sides). It is a pull box:
  studs L1, L2, L3, N are the four bars, a 4" knockout takes your conduit, and its Cat6 jack is the
  run's data channel. Splice with an empty hand. One feed per run; a run with none is dead.
- **Rail Collector** (crafted with four Collector Shoes): the same box on the body. Put it within
  three blocks of the rail in a straight line, in any direction: on top of the trolley under an
  overhead rail, or beside a wall rail. The arm swings to the first rail block it finds (it tries its
  front first, then straight away from the face it is mounted on) and the shoes sit in that block.
  The rail may be in the world or on another body: a trolley riding a crane bridge that is itself
  a body finds the rail on that bridge. It never connects to a rail on its own body. The run
  still needs a Rail Feed Box touching it, or the goggles say "off rail".
  Turn it with the wrench so its stud row runs the same way as the bars and the shoes line up.
  While they do, and that run has a feed, the collector's studs are the bars and its jack is on the
  run's data channel: plug your Cat6 into the collector's jack on the trolley and into the feed's jack
  on the structure, and the two are one network.
  Both boxes are OpenComputers nodes too, so an OC cable next to them joins; ComputerCraft computers
  reach them through a Network Jack block and a wired modem, as with every other device jack. Goggles say which feed it is on, or "shoes off the rail".
- Contact is checked every half second and carried by hidden Power Grid hanging wires, so it rides
  the body between checks. Running off the end of the rail drops the contact; running back on
  restores it. Several collectors can share one run.
- Rail blocks have no circuit of their own, so a run of any length costs nothing to simulate: the
  collector connects straight to the feed.

A setup diagram for both the rail and the chain is in `docs/rail_and_chain_setup.svg`.

**THHN on terminals.** Since 0.14.1 the THHN gauges count as Power Grid light wires, so they land
on any terminal that takes ordinary wire: the feed and collector studs, the chain anchors, panels,
transformers and Power Grid's own blocks. Before that they only went through conduit.

## 13. Rack and pinion

How a gantry crane on a Create Aeronautics body moves itself along its runway.

- **Rack**: a toothed bar, 12 px of steel with the teeth on top. Lay it in the world along the
  runway, end to end, like a rail. The teeth point away from the face you place it on. On a floor
  it runs the way you face; against a wall it runs along the wall, or up it when you sneak (a
  climbing rack for a hoist). The pinion goes in the block the teeth point into, so a cog over a
  floor rack hangs with its rim just into the teeth.
- **Pinion**: a small cogwheel for the body. It takes rotation like any Create cogwheel, from a
  shaft in line with its axle or a cog beside it. Mount it on the crane so one of its four rim
  sides faces the rack: axle across the runway, the rack in the block its rim looks into. A pinion
  under the crane frame over a floor rack, or beside a wall rack, both work.
- Turn the shaft and the body walks along the rack at the rim speed (shaft rpm x pitch radius,
  0.5 m by default: 16 rpm is about 0.8 m/s, 64 rpm about 3.4 m/s). Reverse the shaft to go back.
  A stopped pinion holds the crane where it is, and the rack keeps it from drifting sideways. If a
  rotation walks the wrong way, sneak-click the pinion with an empty hand to reverse that one
  pinion (the goggles say when it is reversed); `pinion.invert` in the config flips them all.
- Two pinions on one body must walk the same way. Mirrored mounts, one each side of a crane,
  often turn opposite ways and cancel each other out: the crane just twitches. Check the goggles
  on each (a negative "moving" speed on one of them is the giveaway) and reverse that one.
- The pinion only pushes where its rim actually faces a rack block. Gaps in the rack are gaps in
  the drive. Several pinions on one body all push, so a long crane can have one on each leg.
- The push goes through the body's centre of mass, so it never rocks a hanging trolley into its
  guides. Create: Linear Bearing's bearing, casing and moving blocks are made frictionless for
  Sable by this mod, so a trolley riding on them slides freely.
- By default the pinion is `lock`ed to the rack: the body moves at exactly the rim speed however
  heavy it is, and a stopped pinion holds it in place. The body is also kept from turning, so a
  hanging trolley cannot tilt and wedge in its guides. If the guides still drag it short of the
  rim speed, the pinion leans in by up to `force` times the rim speed to make it up; raise `force`
  if it sticks, lower it if it lurches. Solid blocks in the way still stop it. Locked, `gain` and
  `max_acceleration` are not used. Turn `lock` off for a softer drive governed by all three.
- Goggles on the pinion show the rim speed and whether it is on a rack, and if not, why: no rack
  in any of the four cells the rim faces, a rack whose teeth do not point at the cog, a rack that
  runs along the axle instead of across it, or no physics steps at all (the pinion is not on an
  assembled body). The rack may be in the world or on another body.
- Without Create Aeronautics the pinion is just a cogwheel.

**Three-Phase Motor knockouts (0.15.8).** The motor has a conduit knockout on each side of its
terminal box, like the drive. Run conduit into one, splice U, V and W with an empty hand on the
motor, and the goggles list what is spliced.

## 14. FE Inverter (AC fork)

Forge Energy from any mod's cables in, three-phase AC out.

- Feed it FE on any side: Mekanism, EnderIO, Create New Age, anything that pushes Forge Energy.
  It holds a buffer (1,000,000 FE by default) and accepts up to 100,000 FE a tick.
- The dry-type transformer's cabinet, one block wide and two tall: it needs the block above it
  free and takes that cell with it. It is wired like the dry-type, through conduit knockouts:
  four low on the front and four underneath. Run conduit into a knockout and splice its
  conductors onto L1, L2, L3 and the neutral with an empty hand on the front; hanging wire does
  not land on it. Two value boxes on the front: the left
  steps through the nameplate voltages (120, 208, 240, 277, 480, 600, 1 kV, 3.5 kV, 8 kV, 10 kV,
  35 kV, 100 kV), the right sets the frequency in hertz. Sneak-click with an empty hand to say
  whether the figure is line-to-neutral or line-to-line: pick 480 V L-L and each line gets 277 V
  to the neutral. The goggles show both figures, the power delivered and the FE it takes per tick.
- It pays for what it delivers: the real power on the lines costs FE every tick at Power Grid's
  own rate, the `forgeEnergyPerWatt` its FE Inverter and Device Connector use (10 by default: a
  watt is 10 FE a tick, 1 kW is 10,000 FE a tick, which is just what a Device Connector would give
  back for that kilowatt), over the efficiency (95 %). `inverter.fe_per_watt` prices it apart
  from Power Grid if you must; following Power Grid is what keeps that loop lossy. An empty buffer is a
  brownout: the lines go dead and stay dead until the buffer holds a second of the steady draw
  again (at least 2 % of the buffer, never more than 10 %), so a starved inverter does not
  flicker. The goggles show how far the refill has got.
- Goggles show the setting, the power being delivered, the buffer and any brownout. Computers see
  it as `powergrid_inverter`: setVoltage, getVoltage, setFrequency, getFrequency, getPower,
  getStored, getCapacity, isBrownedOut.
- Config section `inverter`: buffer, max_input, fe_per_watt, efficiency.
- **No free energy.** The Three-Phase Motor carries only as much Create stress as its
  electrical draw buys: full-load watts times its efficiency (90 %) over the watts a stress unit
  is worth, which by default is Power Grid's own figure for its motors and generators (about
  0.159 W per SU, so a kilowatt buys about 6,300 SU; `energy.watts_per_su` overrides it). More
  voltage, more stress, more FE. A loop inverter, motor, Create New Age generator and back loses
  almost everything per lap: New Age pays 0.59 FE a second for a stress unit the motor bought for
  0.159 W, which is 32 FE a second. Setting `watts_per_su` below about 0.003 (at 10 FE per watt)
  turns that loop into a source of energy.
- **It draws what it carries.** The motor's windings are retuned every few ticks so its real
  draw is the stress it is actually carrying, its share of the network's load, times the watts a
  stress unit is worth, over its efficiency. An idle motor takes 3 % of its full-load draw for
  magnetising and friction; one on a network that is overstressed carries everything it has,
  like a locked rotor, and draws full load until something gives. The goggles show the stress
  carried and the watts asked for. A supply that cannot deliver those watts sags, and the motor
  takes what the sagged voltage allows.

## 15. Laser Rangefinder

A plate with a barrel that points away from the face you mount it on, and a Cat6 jack on the
plate. Every couple of ticks it fires a ray along the barrel and keeps the distance to the first
thing it meets:

- a block of the world,
- a block of a physics body (a crane, an elevator car, a ship),
- an entity: a Create contraption, a vehicle, a mob. Items and wires are ignored.

Mounted on a body it measures from wherever the body holds it, so one on the trolley looking down
the runway reads the distance to the end stop, and one at the bottom of a shaft looking up reads
the car's height.

- **Goggles** show the distance and what it hit, or "no target within N blocks".
- **Computers**, over the jack's Cat6 or an adjacent OC cable, see `powergrid_rangefinder`:
  getDistance (blocks, -1 for nothing), getTarget (none, block, body, entity), getRange, setRange.
  OpenComputers can also setChangeThreshold(blocks) to get a `distance_change` signal whenever the
  reading moves by that much, so a crane program can wait on it instead of polling.
- **Comparator** behind it: 15 with the target at the barrel, falling to 0 at the range limit, so
  setRange also scales the redstone.
- Config section `rangefinder`: max_range (512), default_range (128), interval (2 ticks).

## 16. Cam-Lock Boxes

For portable generator sets: a box with five cam-lock receptacles, L1, L2, L3, N and G, that
take ordinary wire (THHN included; no special cam cables), and two 4" conduit knockouts, one on
each side. Mounts on any face and turns four ways like the other devices.

- Each pole passes straight through: whatever hangs on a receptacle is on the same pole as the
  conductor you splice to it from a knockout. Open the splice editor with an empty hand.
- Two ratings: **100 A** and **400 A**. Each pole goes through a contact rated for the box, so pulling
  a quarter more than the rating through the lines heats the box like any overloaded Power Grid
  device; keep going and it burns. The goggles show the current on each pole and warn in red.
- A generator set on wheels (a Create Aeronautics body) with a box on it plugs into the building's
  box with five hanging cables, cam to cam. The cables stretch with the body like any hanging wire.
- Recipes: the 100 A box is copper ingots in an iron plate frame; the 400 A box is a 100 A box
  between copper blocks in an iron plate frame.

## 17. Load Bank (AC fork)

A dummy three-phase load for testing generators, inverters and wiring: three resistors in star
from L1, L2, L3 to the neutral, in a wall cabinet (four lugs low on the door, four conduit
knockouts, two value boxes).

- Left box: the load, 0.5 kW to 5 MW, for all three phases together. Right box: the line-to-neutral
  voltage that load is rated at. Together they fix the resistance of each phase, which the goggles
  show along with what the bank really draws at the voltage it is given. Feed a 10 kW at 277 V
  bank with 120 V and it draws about 1.9 kW, like any resistor.
- For an exact figure, sneak-click the door with an empty hand: a small screen takes the load in
  kilowatts and the rated voltage as typed numbers (Enter applies). A typed figure overrides its
  box until you turn that box, or press "Use boxes".
- It never overheats; a load bank is built to burn its power off. Everything upstream still can.
- Recipe: copper coils and an encased fan in an iron plate frame.

## 18. RF Connector (AC fork)

Power Grid's Device Connector for Power Grid's AC: AC in, Forge Energy out, never the other way.
A box the size of the conduit switch, mounted on any face and turned four ways like it, with one
conduit knockout and an orange port on top.

- Run conduit into the knockout and pull two wires through: the first two land on **Line** and
  **Neutral** by themselves, so there is nothing to splice (an empty hand still opens the editor
  if you want to move them). It is a single load from line to neutral; no RF device needs three
  phases, so feed it one line and the neutral of whatever you have, 120 V or 277 V alike.
- It hands Forge Energy to every block touching it that takes FE: machines, cables, batteries,
  from any mod. Put a Mekanism machine against it and it runs. Nothing can push FE into it, and it
  takes nothing back, so a loop through an FE Inverter only loses what both lose.
- It draws only what is being taken. The FE missing from its buffer, at Power Grid's FE per watt,
  is what it asks the line for each tick; with nothing drawing, its load is as good as open. At
  1 FE per watt per tick a machine taking 1,000 FE a tick costs about 1.05 kW. The load never goes
  below 0.1 ohm, so a sagging line is not shorted.
- Goggles show the FE being supplied, the power drawn with the voltage and current, and the
  buffer. Config section `rf_connector`: buffer (100,000 FE), max_output (100,000 FE a tick,
  which also caps the draw), efficiency (95 %).
- Recipe: a Power Grid Device Connector between two iron nuggets, a nugget below.

## 19. Helm

A pedestal with a console and a wheel, and a Cat6 jack on the back of the console. It is a
keyboard for a computer that does not need a screen: right-click it with an empty hand and every
key you press goes to the computers on that jack's network, by name, while your view stays your
own and the mouse still looks around. You stand still at it. The ~ key (grave, left of 1) lets
go, and so does opening any screen (Escape included), walking more than five blocks away,
logging out or dying. Only one player can hold a
helm; the goggles say who.

- **Keys** are named as the controls screen names them: `w`, `a`, `space`, `left.shift`,
  `left.control`, `up`, `keypad.1`, `f`, and so on. Mouse buttons are `mouse.left`,
  `mouse.right` and `mouse.middle`, and the wheel sends `scroll.up` or `scroll.down` as a press
  and release together. While you hold the helm, the game does not see any of them: no inventory,
  no chat, no attacking, no walking.
- **Computers** see `powergrid_helm` over the jack's Cat6 or an adjacent cable. Poll with
  `isDown(key)` and `getPressed()`, or wait on events: OpenComputers gets the signals `helm_key`
  (name, pressed), `helm_taken` (player) and `helm_released`; CC: Tweaked gets the same as events.
  `isManned()` and `getHelmsman()` say who is there. When the helmsman lets go, every key still
  down is released first, so a drive program never sees a key stuck.
- A helm on a physics body measures its five blocks from wherever the body holds it, so you can
  stand at the wheel of a moving crane or ship.
- A **Ship Instrument Module** in a controls cabinet on the same body gives the PLC and an HMI
  the heading, attitude, speed and climb (section 20), so a rung can fly the helm's keys through
  the computer that reads them.
- A ten-line OpenComputers driver for a crane: wait on `helm_key`, and on `w`/`s` set the drive
  forward or reverse, on their release stop it; `space` as a brake. The whole bridge is then one
  block, one cable and one computer, with no screen anywhere.
- Recipe: a Create cogwheel over a network jack between iron plates, a plate below.

## 19a. Radio Remote and Radio Base

The helm without the pedestal. The **Radio Base** is a small box with an antenna and a Cat6 jack
on its back; cable it to a computer or to a controls cabinet's internal jack and it is a
`powergrid_radio` component with the helm's methods (`isManned`, `getHelmsman`, `isDown`,
`getPressed`) and signals (`radio_key`, `radio_taken`, `radio_released`), and the PLC discovers it
as `radio1`. The **Radio Remote** is a handheld item: right-click a base with it to pair, then
right-click with it anywhere in that dimension and your keys go to the base as if you stood at a
helm, with no range limit, so it drives a vehicle from the ground or a crane from the floor. You
keep the base while the remote is in either hand; putting it away, or ~, lets go. The base must be
loaded, which on a vehicle it is while anyone is near it. One base takes one holder at a time;
several remotes may be paired to the same base.

## 20. Controls Cabinet

A wall cabinet with DIN rails and wiring ducts inside, laid out as you like, and a door that takes devices anywhere on it, for the operator side of
a machine: cream painted steel with a black trim stripe, an orange mounting plate carrying the rails and the
ducts, with the wires of every splice you make showing from the terminals into the ducts and running
on through them to wherever they go; the duct lids come off for a viewer in Engineer's Goggles (wall
view on) or with wire cutters in hand. It mounts on a wall like the CT cabinet, has twelve conduit knockouts (four top, four
bottom, two each side) and one Cat6 jack on the left side, as you face the door, that puts the whole cabinet on the
computer network as `powergrid_controls`. The door is an item, a **Controls Cabinet Door**, hung
on the front like a breaker panel's cover: until it is hung, and whenever it is swung open
(sneak-right-click with an empty hand), the rails and the modules on them are in view, a
module clips onto the rail where you click, and wire cutters take off the module under them. The door's
devices swing out with it and cannot be worked until it is shut. Wire cutters while sneaking take
the door off again once its cells are empty.

**Your first cabinet, in order.** The rest of this section is a reference; this is the path.

1. Put the cabinet on a wall. Bring a run of conduit from a breaker panel to one of its
   knockouts and pull a hot and a neutral through.
2. Right-click the cabinet with a **24 V Power Supply** module. With the rails in view it clips
   onto the rail where you click; through a shut door it takes the first clear place on the rails. Open the cabinet
   (empty hand on the front) and splice the hot to the supply's **L** and the neutral to its
   **N**, the two pins on top of it; its **+** and **-** underneath are the DC bus it makes, 12,
   24 or 48 V as set in its settings. Goggles on the cabinet should now say the bus is powered;
   if they say it is not, the breaker is off or the splices are wrong. The I/O modules run on
   that bus; nothing below works until this reads powered.
3. Right-click the cabinet with an **8-Channel Input** module and then an **8-Channel Output**
   module: slot 2 and slot 3 (a module takes the lowest free slot number whatever rail it stands
   on; the cabinet view lists them).
4. Hang a **Controls Cabinet Door** on the front and right-click a door cell with a **Momentary
   Button**, and another cell with a **Pilot Light**. Open the cabinet (empty hand on the front,
   off a device): it is drawn as it is built, the rails of modules with their terminals above and
   below each one and the door's cells under it, every device with its own pins. Splice the
   supply's **+** to the button's **1**, the button's **2** to input channel **1** of the input
   module, and the input module's **COM** to the supply's **-**. Splice output channel **1** of
   the output module to the light's **A1** and its **A2** to the supply's **-**. Click a module
   or a cell to see its settings; the **List view** link at the top right shows everything.
5. Right-click the cabinet with a **PLC Module** and splice its **+** and **-** to the supply's
   **+** and **-**: a PLC with nothing across those two pins does not run. Click it in the
   cabinet and open the PLC. Put
   down a **Tag** block and set its name to `X2.1` (the input module, whose ID is 2, channel
   1), a **Set tag** block set to `Y3.1` (the output module, ID 3, channel 1), and drag a wire from the
   Tag's output pin to the Set tag's input pin. Press **Apply**. The top bar says "PLC running";
   if it says "PLC: no blocks", the program did not apply.
6. Press the button on the door. The light comes on while it is held. That is the whole loop:
   door device to input channel, program, output channel to door device. Everything else in
   this section is more of the same with other modules and other blocks.

**When it does not work.**

- *Goggles say unpowered*: no power supply on the rail, or less than 50 V between Line and
  Neutral. Check the breaker and the splices.
- *The screen shows no modules*: the modules are not on the rail. Right-click the **cabinet**
  with the module, not a door cell; door cells take devices.
- *The PLC sees nothing*: the bus is unpowered, or the tag names do not match the slots. Count
  the rail from the first slot: `X2.1` is slot 2, channel 1, whatever the module's kind.
- *An HMI finds no cabinet*: its Cat6 is not on the cabinet's jack (either jack will do), or the
  cable is broken somewhere between. A switch in between is fine.
- *A drive does not answer the PLC*: the drive is not on the cabinet's **internal** jack's
  network, or the cabinet's PLC port was used by mistake (that port is for computers watching
  the PLC, and sees nothing behind it).

- **The rails** take eight modules a section between them, fitted by right-clicking the cabinet with one, or dragged on from the layout screen's Plate tab: a **24 V Power
  Supply** (the bus is live while it sees at least 50 V between the cabinet's Line and Neutral
  terminals; without one nothing works), **8-Channel Input** modules, **8-Channel Output**
  modules and **2-Channel Relay** modules. Each relay contact is a pair of terminals in the splice
  editor, Relay n.k COM and NO, that the computer closes; wire a motor starter or a light circuit
  through one. Modules come off with the Remove buttons in the cabinet's screen, or with wire
  cutters while sneaking.
- **The door** takes up to 64 devices a console, fitted by right-clicking where one should go: **E-Stop** (press to
  latch, press again to twist out; it stays pressed with the power off), **Toggle Button** (a push button that stays in until it is pressed again),
  **Momentary Button** (half a second), **Up Button** and **Down Button** (momentary, with an arrow
  on the cap), **Selector Switch** (three positions, left, centre, right), **Pilot Light** (five
  colours), **Buzzer** (a horn on an output, sounding while it is on), **Number Display** (four
  digits the computer writes), **Speed Dial**, and since 0.130 a **Slider** and a **Rotary Knob**
  (0 to 100 %, wired like the dial), a **Rotary Switch** (2 to 8 positions, set with a wrench on
  it; sneak with the wrench for spring return to the first position; position p closes the input
  channel p past the one it is wired to, and the PLC reads the position in its `D` tag), a **Key
  Switch** (two positions, turned only with a **Control Key** in hand), a **Round Gauge** and a
  **Linear Gauge** (a needle or a bar over an analog output's value, wired like the display; a
  wrench cycles the full scale through 10, 100, 1000 and 10000), a **Hooter** (a warbling horn on
  an output; a wrench picks one of four tones) and a **Panel Clock** (the world's time, nothing to
  wire). Devices come out with Remove or with cutters on the cell. Every
  device can carry a **label**, typed in the cabinet screen and drawn under it on the door, and a
  **colour** from the pilot light's five, which colours a button's cap. A
  button can be **backlit**: pick an output channel on its second row and its cap glows while that
  output is on, dims while it is off, so a start button can show the machine running.
- **Laying out the door.** A device goes in wherever you click on the door, not into a fixed
  cell; it keeps the lowest free device number (`D1`.. `D64`) for its tags, and a console holds
  64 devices however many sections it has. The **Mimic Marker** moves
  devices and draws mimic diagrams: click a device to pick it up (it gets an amber frame) and
  click where it should go; click two empty spots to draw a **line** between them in the
  marker's colour (right-click in the air to cycle white, black, red, green, blue, yellow, orange
  and grey); sneak-click a line to rub it out, or to put down whatever you picked up. **Lettering**
  goes on the face with a renamed name tag (or the label maker) while **sneaking**: the words
  sit where you click, white, or in the colour of a marker held in the other hand; the marker
  then picks lettering up and moves it like a device, and a sneak-click on it rubs it out. Up to
  64 texts of 32 characters a console. Lines go
  anywhere on the door, across extension sections too, so a single-line diagram of the plant can
  run between the switches and lights that stand for its parts.
- **The layout screen.** The cabinet view (empty hand on the face) has a **Layout** link at the
  top: the face drawn to scale, every section of it, laid out with the mouse. **Select** drags a
  device or a text where it goes (the arrow keys nudge the selected one, Delete takes it off,
  Ctrl+Z undoes); drag a device **well off the face** and it goes back into your inventory.
  **Line** draws a mimic line by press and drag in the toolbar colour; right-click a line to rub
  it out. **Text** letters the face: click where the words go, type them, pick a colour and a
  size (small, normal, large), OK; right-click a text to change it. **Snap** holds positions to
  whole or half pixels. The **palette** on the right lists the device items in your inventory (the wheel scrolls it):
  drag one onto the face and it is fitted there, one item used per drop, with the lowest free
  `D` number, wiring and labels as if you had clicked it on. Taking a device off and undoing that
  refits it fresh, so its wiring and label are lost; everything else undoes exactly. A second row
  of buttons works on the selected device and the whole face: **Rotate** (or R) turns it a quarter
  clockwise, so a toggle can lie sideways or a gauge read upside down; **Size** (or + and -) steps
  it through 0.6, 1, 1.5 and 2 times its usual size, a big mushroom E-stop or a small pilot light,
  and a device that no longer fits at the edge moves in; **Copy** takes the whole layout, devices
  with their places, turns, sizes, labels and colours, lettering and lines, to a clipboard kept
  until you quit the game, and **Paste** lays it over the console whose layout screen is open:
  lettering and lines replace what was there, each copied device moves the one of its kind the
  console already has (the same `D` number first) or is fitted from your inventory, and one you
  have none of is left out, as the message after the paste says. A paste is not undone step by
  step; copy the console first if you may want it back.
- **The Plate tab.** The layout screen's second tab, on a cabinet (a desk or a panel has no plate
  to see), is the mounting plate behind the door drawn to scale: the orange plate of each
  section with its DIN rails, wiring ducts and modules as the open cabinet shows them. Every
  cabinet starts with the two rails and two ducts it always had. **Rail** lays a DIN rail by
  press and drag sideways; **Duct** lays a wiring duct by press and drag, across or up and down,
  a duct's width wide. **Select** drags a rail or a duct where it goes (a rail carries its
  modules with it) and, once one is selected, drags either end to stretch or shorten it; Delete
  takes it off, a rail only once it is empty; the arrow keys nudge. The **palette** lists the
  module items in your inventory: drag one onto a rail and it clips on there, one item used, in
  the lowest free slot number; drag a fitted module along its rail or onto another, or well off
  the plate to take it back into your inventory (its settings are lost, as with cutters).
  Nothing may overlap, leave the plate or cross a section's wall, and a module must stand on a
  rail; the cabinet says why when it refuses. The wiring tails leave each module for the nearest
  duct above or below it, and a splice whose ends both reach a duct runs on inside the ducts from
  the one to the other through every duct on the way, so the ducts you lay are the ones the wires
  take: two ducts that do not touch carry no run between them until one joins them, and a duct
  ending at a section's floor joins one starting at the roof of the section below. A hand-wired
  door device's wire crosses the back of its own door section to a loom on the hinge, through
  the loom into the box and in to the duct beside the hinge, where it runs on like any other
  end. The Plate tab draws the ducts open with the runs inside. A module
  clicked onto the open cabinet clips onto the rail under the click; through a shut door it takes
  the first clear place, rails from the top down. An extension added later brings the default
  rails and ducts for its section; one taken away takes its rails, ducts and modules with it.
- **Working the devices.** Buttons click. The dial, slider, knob, selector and rotary switch are
  **held and dragged**: hold the use key on one and move the crosshair across the door (up and
  down for the slider) and it follows, half a block of travel for the whole range; let go and it
  stays. A quick click still steps it as before, a **sneak-click steps it back** (a dial, slider
  or knob down a step, a selector or rotary switch to its previous position), and the **scroll wheel** over one with an empty
  hand steps it too. The same goes for devices on a control station.
- **The cabinet view** (empty hand on the door off a device, or sneaking) is the one screen: the
  DIN rail drawn as it is built, every module side by side with its terminals along its top and
  bottom edges, numbered as on the device (`L1`..`T1`.. on a contactor, `13`/`14` on a relay, `1`
  to `8` on an I/O module), the supply's `L` and `N` at the left end, a wireway between one rail
  and the next, the conduit knockouts in two columns either side, and the door's cells below.
  Click a pin and another to splice, as in any box. Every door device but the clock is
  wired by hand, with terminals of its own on its cell in the cabinet view: `1` and `2` of a
  button's or toggle's contact, an E-stop's contact that opens when it is pressed, `C`, `L`, `R`
  of a selector, `+`, `W`, `-` of a speed dial (a potentiometer), `A1` and `A2` of a pilot light
  or buzzer, which light or sound on 5 V or more across them, `X1` and `X2` of a lit button's
  lamp, and `+` and `-` of a number display or gauge, a voltmeter that shows the volts across
  them scaled so 10 V is its full scale (a wrench cycles the full scale: 10, which is volts as
  they are, 100, 1000 or 10000). A button for the PLC goes from the supply's `+` through its contact into an input
  module's channel; a light on a PLC output goes from the output module's channel to the
  supply's `-`; a start button can just as well go straight into a contactor's coil or a drive's
  `DI1`. The `<` `>` beside a device in the cabinet view lay those splices for you: pick an input
  channel and the button is spliced from the supply's `+` through its contact into the channel,
  with the module's `COM` on the supply's `-`; pick an analog output channel for a display and
  its `+` and `-` go across the channel and `COM`; pick *not wired* and its splices come off.
  The wires are real: they show in the splice view and the ducts, and cutting them there unwires
  the device, which the view then reports beside the arrows. Every pin of
  every module is listed in [docs/CONTROLS_CABINET_PINOUT.md](CONTROLS_CABINET_PINOUT.md). The
  **List view** link shows every slot and cell on one page.
- **Computers** see `powergrid_controls`, with slots, channels and cells numbered from 1:
  isPowered, getVoltage, isEStopped, getModules, getDevices, getInput(slot, ch), getInputs(slot),
  setOutput(slot, ch, on), getOutput, setRelay(slot, ch, closed), getRelay, setDisplay(cell, value),
  getDeviceState(cell), getLimits. OpenComputers signals and CC: Tweaked events: `input_change`
  (slot, channel, state), `estop` (active) and `device` (cell, type, state) when a player works
  something on the door. An unpowered bus reads every input as off.
- The power supply draws about 15 W plus 2 W per module from Line and Neutral at whatever
  voltage it is given, 120 V or 277 V alike.
- **VFD Control Module.** Runs a drive with no computer at all. Fit one on the rail, and in the
  cabinet's screen choose which drive it commands from those found over the cabinet's Cat6 (a
  Three-Phase Drive, set in hertz, or a Digital Voltage Regulator, set in volts) and set its
  minimum and maximum (the arrows step by one; hold shift for ten, control for a hundred). Its
  pins are `+24`, `DI1` start, `DI2` stop, `DI3` reverse, `+10`, `AI` speed and `COM`: a
  momentary button from `+24` to `DI1` and another to `DI2` (they latch a run on their rising
  edge), a toggle or selector to `DI3`, and a **Speed Dial** with `+` on `+10`, `-` on `COM` and
  `W` on `AI`. The dial steps from 0 to 100 % in tens with each click and sets the drive between
  the minimum and the maximum. Set to **PLC / Modbus** in its settings, the pins are ignored and
  `V<slot>.start`, `.stop`, `.reverse` and `.speed` from the PLC or a computer run it. A pressed
  E-stop anywhere on the door, or a dead bus, stops every drive. One cabinet can run as many
  drives as it has VFD modules, each with its own buttons.
- **Drive Module.** A drive on the rail itself, two slots wide on one rail, instead of a drive block
  somewhere over the Cat6. Splice the lines to its first slot's `L1`, `L2`, `L3` (on stock Power
  Grid a DC supply to `L+`, `L-`) and the motor to `U`, `V`, `W` (`M+`, `M-`). It is run exactly
  like the VFD Control Module, from the control pins on its second slot (`+24`, `DI1` start,
  `DI2` stop, `DI3` reverse, `+10`, `AI` speed, `COM`, the references made from its own line
  input) or from the PLC in PLC / Modbus mode; the minimum and maximum (hertz on the fork, volts
  on stock) are set in its settings, and a pressed E-stop stops it. Its rated volts and hertz set the volts per hertz it holds, and its ramp sets
  how fast the output follows the dial. Tags `V<slot>.run`, `.hz`, `.out`, `.amps` and `.in` read
  it.
- **Relay-panel devices.** Four rail devices run basic controls with no PLC and no computer:
  each has a coil closed by one **rung** of ladder text, typed in the cabinet's screen. A
  **Contactor** (tag `K` plus its slot, so `K3` in slot 3) has one power pole on its slot's
  terminals, `K3 L1` in and `K3 T1` out in the splice editor; right-click the cabinet with a
  **Contactor Pole** for a second, third and fourth (`L2`/`T2` and so on), and run the motor's
  lines through them. A **Control Relay** (`CR`) has two normally open contacts (`13`-`14`,
  `23`-`24`) and two normally closed (`31`-`32`, `41`-`42`) on its terminals. A **Timer Relay**
  (`TR`) takes its rung as its input and gives on delay, off delay, interval or flasher at a
  set time, with a `15`-`18` NO and a `25`-`26` NC contact. A **Voltage Monitor** (`VM`) has
  no rung: it closes `11`-`14` (and opens `21`-`22`) while the cabinet's Line, or the three
  phases landed on its `L1`, `L2`, `L3` sense terminals, sit between its under and over
  percentages of the nominal voltage for its delay, and, with the AC fork, come in the phase
  order it is set to want, reading each phase against its `N` terminal or phase to phase as it
  is set, and tripping on whichever of under voltage, over voltage and a lost phase are ticked
  (tick none and it is a plain meter that never opens). Its readings are tags for the PLC and an
  HMI: `VM4.V1`, `VM4.V2`, `VM4.V3` each phase to N, `VM4.V12`, `VM4.V23`, `VM4.V31` line to
  line, `VM4.HZ` the frequency (on the AC fork), `VM4.V` the lowest reading as it is set to read,
  `VM4.FAULT` why it is open. A **Protective Relay** (`PR`) has no terminals at all: it watches
  one switchgear breaker over the cabinet's network, chosen by its `Q` number in the screen,
  as a **50/51 overcurrent** relay (pickup in amps; inverse time, so twice the pickup trips in a
  quarter of the delay and eight times trips at once), a **27 undervoltage** relay (pickup in
  volts of bus L1 to neutral; a dead bus does not count) or a **32 reverse power** relay (pickup
  in kilowatts flowing from the load back into the bus, for a generator feeder). Past its pickup
  for its delay it fires that breaker's trip coil and stays tripped, red in the screen, until
  **Reset** there or `PR5.RESET` from the PLC; `PR5` or `PR5.TRIP`, `PR5.PICKUP`, `PR5.VALUE`
  (what it reads), `PR5.SET`, `PR5.UNIT` and `PR5.FUNCTION` are its tags. It needs the control
  bus live, as a real relay needs its DC supply.
- **Instrument modules.** Two rail modules read the world outside the cabinet and have no
  terminals. The **Ship Instrument Module** reads the Create Aeronautics or Sable body the console
  rides: `SHIP` is 1 on a body, `SHIP.HDG` the heading in degrees (0 north, 90 east), `SHIP.PITCH`
  and `SHIP.ROLL` in degrees (bow up and right side down positive), `SHIP.HDGRATE`,
  `SHIP.PITCHRATE` and `SHIP.ROLLRATE` in degrees a second, `SHIP.X`, `SHIP.Y` (or `SHIP.ALT`) and
  `SHIP.Z` the console's place in the world, `SHIP.SPD` the speed over the ground and `SHIP.VS`
  the climb, both in metres a second. The console's back points to the bow, so a desk whose
  operator looks forward past it reads straight. Off a body it reads level and still at its own
  block. With a rung driving the helm's keys through a computer, or an Analog Output module,
  that is what an autopilot needs. The **Reactor Instrument Module** needs **Create: Split the
  Atom**: sneak-click the module item on a reactor vessel, steam generator, turbine, pressuriser,
  pump, condenser, cooling tower, generator, accumulator, reinforced pipe, fuel rod, control rod
  guide or one of that mod's System Links to link it, then fit it. `RX3` (slot 3) is 1 while the
  linked block answers, and every channel and alarm of that system is a tag under it by its own
  name, `RX3.CORE_TEMPERATURE`, `RX3.PRESSURE`, `RX3.ROD_INSERTION`, `RX3.HIGH_PRESSURE` and so
  on, with the short names `TEMP`, `PRESS`, `RODS`, `FLOW`, `POWER`, `LEVEL` and `RPM` standing
  for the nearest channel the system has; `RX3.FAULT` is 1 while any red alarm is up, `RX3.KIND`
  says what it is linked to, `RX3.RAD` is the dose rate at the linked block in grays an hour (at
  the cabinet when unlinked), and writing 1 to `RX3.SCRAM` drops every control rod of a linked
  reactor. The cabinet's **Scan** lists the tags the link has right now. Rod position is set by
  Create's pistons and pulleys, as that mod has it, so a rung drives them through a Redstone
  Port. The module remembers its link when it is taken off the rail.
  Every coil has `A1` and `A2` terminals on its device and must be fed: splice them to the
  supply's `+` and `-` for a **24 V** coil, or to a line and neutral for a **120 V** or
  **208/240 V** one, straight or through whatever contacts you like, since the coil pulls in only
  while the volts across it are within 70 to 110 % of its rating. A cabinet of line coils needs
  no power supply module at all. A pressed E-stop drops every coil. The rung, when there is one,
  is a contact in series with that wiring; a coil with no rung simply follows its terminals. The
  rung uses the PLC's names and the devices' own: `D1` a door cell, `X2.1` an input
  channel, `B1.2` a station cell, `K3` or `K3.13` a contactor's NO auxiliary, `K3.21` its NC,
  `K3.OL` its overload tripped, `K3.A` its amps, `CR2.NC`, `TR1`, `VM4`; `!` not, `&` and, `|`
  or, `^` rising edge, brackets and comparisons. The classic start/stop station is a momentary
  Start in cell 1, a momentary Stop in cell 2 and the rung `(D1 | K1.13) & !D2`: the contactor
  seals itself in through its own auxiliary. A star-delta starter is three contactors and a
  timer; a motor interlock is `K2 = D3 & !K1`. Rungs scan every tick in slot order. An
  **Overload Relay** right-clicked onto the cabinet clips under the first contactor without
  one, reads the hottest pole's current and trips the contactor on a class 10 curve (ten
  seconds at six times its full-load setting, about a minute at twice, a quarter of an hour at
  1.2 times); set its amps in the screen, reset it there once it has cooled, or from a rung or
  computer by writing `K3.RESET`. The PLC and computers read every device by its tag and may
  drive a coil by writing it (`K3`, `CR2`, `TR1`), which is OR'd with the rung; `readTag` and
  `writeTag` on the peripheral do the same.
- **Controls Cabinet Extension.** Placed directly under a cabinet, or under its first extension,
  on the same wall, it adds eight rail slots and another block of door on the same control bus, with four
  knockouts along its bottom and two down each side; up to two extensions per cabinet. The slots
  number on from the head's: an extension's rails are slots 9 to 16, so a tag there reads `X9.1`;
  devices keep their `D` numbers wherever they sit. Everything stays in the head cabinet, which draws
  the extension's devices and answers every click on it; the extension's own knockouts take
  conduit and their wires appear in the head's splice screen. The head's bottom knockouts must
  be free before an extension goes on, as it covers them. Breaking an extension drops whatever
  sat in it and takes the extensions below it with it.
- **Control Station.** The cabinet's door, four cells at a time, anywhere the Cat6 reaches: a
  small box on the wall that takes the same buttons, lights, dials and displays, with two
  jack pins underneath that share one node, so stations daisy-chain from one to the next and
  on to the cabinet's internal jack (a switch works too). Fit devices by right-clicking the
  face with them, work them with an empty hand, and right-click elsewhere or sneak to open
  the station's screen, where each cell is wired to a cabinet module channel exactly like a
  door cell: a button to input 1.3, a light to output 3.1, a dial to a VFD module's speed. A
  new device takes the first free channel by itself. The cabinet reads station inputs every
  tick, station E-stops stop everything, and station lights follow the cabinet's outputs.
  Each station has a number, set in its screen, and the PLC reads its cells directly as
  `B1.1` to `B1.4` for station 1. An elevator is a station per floor with an up and a down
  button and a lamp each, all on one chain back to the cabinet.
- **Redstone Port.** A network jack that puts out redstone. Mount it like a jack, cable it to
  the cabinet (or a switch on the way), and the PLC writes its level with a Set tag on `RS1`
  (0 to 15; the number is the port's, counted up by clicking it with an empty hand and down by
  sneaking). It powers its neighbours and the block it sits on like a lever, so a ship's
  wheel, a redstone-driven device or a comparator chain can be run from the program, the HMI
  or a computer through the cabinet. Reading `RS1` gives the level it is putting out. The
  lamp on the plate lights while the level is above zero.
- **Wiring the modules.** Relay modules put a COM and an NO terminal per channel in the splice
  screen (sneak-click the cabinet). Digital In and Digital Out modules put one terminal per
  channel there too, but only for channels that no door device is wired to: wire a button to
  input 1.3 in the cabinet screen and terminal I/O 1.3 disappears from the splices, pull the
  wire off and it is back. An input channel turns on when its terminal sees at least 12 V
  against Neutral, so a contact that feeds it either Line or the 24 V control bus closes the
  input. An output channel's terminal puts the cabinet's **24 V DC control power** on it while
  the channel is on (stepped down from Line by the supply module), enough to drive a
  contactor coil, a pilot lamp or another cabinet's input; off, the terminal floats. For your
  own control supply use a Relay module's dry COM and NO contacts instead. Terminals exist only while the module is
  in the slot.
- **Analog Input Module.** Four channels. Each has a terminal in the splices that reads its
  volts against Neutral, or takes a Speed Dial wired to it in the cabinet screen, which then
  reads 0 to 100. The PLC sees them as `AI1.1` and so on, a computer through `getAnalog`.
  Scale blocks turn volts into whatever the program wants.
- **Analog Output Module.** Four channels the PLC writes as `AO1.1` and a computer with
  `setAnalog`. A Number Display spliced across a channel and COM shows its volts; one put on
  the channel in its settings shows the number itself; the values are read back with
  `AO1.1` and `getAnalogOut`. Each channel is also a terminal in the splices, 1 to 4 against
  the module's COM, that puts out the written value as volts (within 24 either way, nothing
  while the bus is dead): wire one to another cabinet's Analog Input, an Analog I/O module's
  input or a meter and the number travels as a voltage.
- **Module IDs and the bus wire.** Every module has an **ID**, 1 to 99, set in the cabinet view
  with the `<` `>` beside it: the number in its tags, so `X3.1` is channel 1 of the input module
  with ID 3 and `K3` the contactor with ID 3, wherever on the rail each stands. A module's ID is
  its slot number until you change it. Two modules of one kind with one ID: the lower slot
  answers, and the view says so. The PLC and the modules it runs over a bus (input, output,
  relay, analog in and out, VFD and drive modules, the ship and reactor instruments) each have
  **IN** and **OUT** at the end of their bottom row: splice the PLC's OUT to a module's IN, that
  module's OUT to the next one's IN and so on, and the chain is the PLC's bus, drawn through the
  ducts in teal like any wire. A PLC runs only the modules on its bus, and a module on no bus
  answers no PLC; until a cabinet has any bus wire at all, every PLC runs every module, so an
  old cabinet changes nothing until you start wiring. Contactors, relays, timers and monitors
  have no bus terminals: every PLC sees and drives them, as the rungs do, and computers, HMIs
  and the rungs see every module whatever the bus. Two PLCs on one rail each have their own
  program, Program button, power sense and error; a program stays with its PLC, waiting while
  the module is off the rail for the next PLC fitted.
- **PLC Module.** A block-diagram PLC, drawn in the cabinet's screen the way a Q-SYS or
  function-block program is: blocks from a palette, wires from output pins to input pins, and
  the live value of every pin shown while it runs. The program scans every tick while the bus
  is live. No computer is needed anywhere. Blocks:

  - **Tag / Set tag / Constant.** A Tag block reads any cabinet name: `X1.1` an input (the
    input module with ID 1, channel 1), `Y1.1` an output, `R1.1` a relay, `V1.run` / `V1.start` / `V1.stop` /
    `V1.reverse` / `V1.speed` a VFD module, `D3` the device in door cell 3, `E` the E-stop,
    `P` the power, `C1` a coil, `N1` a network bit, `RS1` a redstone port's level. Set tag writes one.
  - **Logic.** And, Or (2 to 8 inputs), Not, Xor, Rising edge, Falling edge, SR latch,
    Toggle, Select.
  - **Timers.** On delay, Off delay, One-shot and Blink, in ticks.
  - **Math.** Add, Subtract, Multiply, Divide, Compare, Scale, Clamp, Counter, Smooth (a
    low-pass filter), and Throttle: Up and Down move a value by a step per tick, or per press,
    kept between min and max, resetting to a start value, and optionally springing back to it
    when neither is held, which makes a helm key into a throttle lever. Hysteresis turns on at
    or above one level and off below a lower one. **PID** is a controller: PV is what you measure,
    SP what you want, Out what to drive (a VFD's speed, a regulator's voltage, a valve), kept
    between Out min and Out max. Kp acts on the error now, Ki (per second) on how long it has
    lasted, Kd (per second) on how fast it is changing; start with Kp alone, add Ki to close the
    last gap, keep Kd small or zero. The integral stops winding while the output sits at a limit,
    and En low holds the output at zero with the integral cleared.
  - **Text.** A Constant with its text field filled is a text constant, for device calls that
    take a name, `helm1.isDown` with `"w"` on its argument pin, or to compare against:
    Compare with `==` or `!=` compares text when either side is text, so
    `helm1.getHelmsman == "Nolan"` is a Device call, a text Constant and a Compare. The text
    tags `S1`, `S2`, ... hold text the way `N1` holds a number: a Set tag block writes one from
    any text pin, a Tag block reads it, an HMI Value widget shows it, and a computer reads it
    with `get("S1")`.
  - **Device call.** Calls a method on any OpenComputers component the cabinet's internal Cat6
    reaches, picked from the devices the PLC discovered (a drive is `three_phase_drive1`, a
    rangefinder `rangefinder1`, and a device with a label goes by the label: see *Device labels*
    under *Breaker panels*), with its arguments on pins and its first result on an output
    pin. Dropped from the Scan, the block comes with as many argument pins as the method's
    documentation lists, named after its parameters (`setVoltage(volts)` gives one pin called
    `volts`), and the names stay in its text as `alias.method(volts)`; a block made from the
    palette starts with none and you set the count. It calls every scan, on the rising edge of
    En, or only when an argument changes.
    Pins carry numbers, so arguments are converted to what the method's documentation says it
    takes: a boolean parameter gets true for nonzero and false for zero, a string gets the
    number's text. If a method's documentation does not say and it rejects the numbers, the
    call is retried with them as booleans. "Arguments as" on the block forces numbers or true
    and false. The same applies to calls from Lua and Rungs blocks.
  - **Lua.** A script with as many input and output pins as you give it, run every scan in a
    sandbox: `In[1]`.. are the pins, `Out[1]`.. the results, `tag(name)` and `tag(name,
    value)` read and write cabinet names, `call(alias, method, ...)` calls a device,
    `devices()` lists them, `print(...)` shows under the block, `tick` counts scans. Globals
    keep their values between scans. Each scan gets 200 000 instructions.
  - **Rungs.** The text ladder from 0.20, one rung per line, for when a line of text is
    shorter than a diagram: `Y1.1 = X1.1 & !X1.2 | C1`, `C1 S= X1.3`, `T1 = TON(X1.5, 40)`,
    `when ^X1.6: drive1.setEnabled(true)`. Rung coils and network bits are the same bits the
    Tag blocks see.
  - **Note.** Text on the canvas.

  Ctrl+wheel or the - and + buttons zoom the canvas out for the whole picture and back in.

  **Scan.** The Scan button lists everything the PLC can reach, in two sections. Each device is
  one line, closed until you click it, so a big plant reads as a list of names; the search box at
  the top narrows the list to the devices, tags and methods whose text contains what you type and
  opens the matches. This cabinet first: the door with `D<cell>` for each device, `E` and `P`,
  then every module on the rail with its tags (`X1.1`.., `Y2.1`.., `R3.1`.., `AI4.1`..,
  `AO5.1`.., a VFD or drive module's `V6.…`, a contactor's `K7`, `K7.COIL`, `K7.OL`, `K7.A`.., a
  relay's `CR8`, a timer's `TR9.ELAPSED`, a monitor's `VM10.V` and `VM10.FAULT`), and the
  program memory written so far: `C`, `N`, `T` and `S` names with their values. Then the controls
  network: every station with the `B<station>.<cell>` tag of each door device, every
  redstone port with its `RS<n>` and `RI<n>`, the fire alarm panel with `FA`, its zones and
  every addressed device, every switchgear section with its `Q<n>` tags (HV sections have the
  jack), each drive with the VFD module that runs it and that module's
  `V<slot>.…` tags, and the HMIs. Every tag shows its live value, refreshed each second, and
  whether the program may write it; click a tag and a Tag block set to it lands on the canvas,
  right-click a writable one for a Set tag block. Then the computer devices on the PC jack, the
  way an OpenComputers analyzer reads a component: alias (the label, if it has one), type and
  where it stands, then every method with its signature and what it does. Read methods, the
  `get…`, `is…`, `has…` ones that take no arguments, are called while the screen is open and
  show their value live, refreshed every second, so a voltmeter reads `getVoltage():number =
  277.3` and a drive `isEnabled():boolean = true`. Nothing else is ever called by a scan. Hover
  a method for its full documentation; click one and a Device call block set to it lands on the
  canvas.
  Every block's settings start with a Name; a named block shows the name in its title bar
  instead of its type, so a canvas reads "Door interlock" rather than "And".
  Right-click a block to set it, drag it by its body, drag from an output pin to an input pin
  to wire, click a wired input to pull its wire off, Delete removes the selected block, drag
  empty canvas to pan. A wire routes itself straight between its pins; drag the wire to put a
  bend in it and steer it around blocks, drag a bend to move it, right-click a bend to take it
  out (up to sixteen bends a wire). **Files** saves the drawing under a name on your own
  computer (`powergrid_modernized/plc/` in the game folder) and loads one back into the editor,
  in any world or on any server; Copy text and Paste text move the whole program through the
  clipboard, so a program is shared as a block of text. A loaded program is not running until
  you Apply it. Apply sends the drawing to the cabinet; the first problem comes back in
  the top bar and outlines its block in red.

  **The external port.** Fitting a PLC module opens the second Cat6 jack on the right side of
  the cabinet, lettered CONTROLS above it (the left one is PC; the two names also show on the
  jacks when you aim at them with a cable), on a network of its own. A computer there sees only component `powergrid_plc`:
  `get(name)` and `set(name, value)` for every name above, `getRungs`, `setRungs`,
  `getError`, `getDevices`, and the signal `plc_bit` when the program moves a network bit. The
  machine runs by itself; the computer watches it and nudges it through N bits, and never sees
  the drives and meters behind the PLC. (On CC: Tweaked the two jacks share one network.)

  **Cabinets talking to cabinets.** Run a Cat6 from one cabinet's PLC port into the other
  cabinet's internal jack and the second PLC discovers the first as `plc1`. Its tags take a
  name, so read and write them from a Lua block: `Out[1] = call("plc1", "get", "N1")` and
  `call("plc1", "set", "N2", 1)`, or from a rung: `Y1.1 = plc1.get("N1")`. Cable the other
  direction too and each can read the other. Joining the two internal jacks instead shows each
  PLC the other cabinet itself as `controls1`, with its `getInput`, `setOutput` and the rest,
  and every device on both.
- Recipes: the cabinet is a network jack in iron plates; modules are iron nuggets around a copper
  coil, pins and redstone, a redstone torch, or a lever; door devices are iron nuggets under the
  obvious part (red and yellow dye, a lever, a stone button, a comparator, glowstone dust, glass
  and redstone).

### Control desks and panels

A **Control Desk** is a controls cabinet laid on the floor: a pedestal with a top that slopes up
and away from the operator, and the devices on the slope. A **Control Panel** is the same
cabinet as a shallow plate on the wall. Both are the cabinet inside, so everything above holds
for them: device items go on where you click, the Mimic Marker lays them out and draws lines,
tags are `D1`.., the PLC and HMI see them over the same two jacks, goggles and the screen read
the same. What differs:

- **The face is fixed.** There is no door to hang or swing; the plate is part of the block.
  An empty hand on the face off a device opens the screen, sneaking or not.
- **The rail is out of sight,** in the desk's pedestal or behind the panel's plate, and is worked
  through the screen. A module right-clicked onto the desk takes the first free slot; sneaking
  wire cutters take the last module off. Splice it in the screen's editor as in a cabinet.
- **Knockouts and jacks** are low down: on the desk, four knockouts on the back and four
  underneath, two on each side, with the PC jack on the viewer's left side and the PLC port on
  the right, both near the floor. The panel keeps the cabinet's places. In a row every section
  has its own four on the back and four underneath (top and bottom on a panel); the PC jack and
  the two knockouts beside it stay on the head's left side, and the PLC port and its two
  knockouts move to the right side of the last section, where the row ends.
- **A row is one console.** A desk placed beside a desk, on its right as you face it and
  facing the same way, joins it: the pedestal runs through, and the new block is the next
  section of the same console, with room for more of its 64 devices and six more
  hidden rail slots, up to three blocks wide. Mimic lines run across the whole row, the Mimic
  Marker moves devices between sections, and every knockout and both jacks on the row belong
  to the one cabinet.
  A desk placed on the left, or facing another way, starts a new console. Breaking a section
  drops a desk and takes the sections beyond it with it; breaking the head takes the row.
  Panels join the same way along a wall.
- Recipes: the desk is iron plates in a desk shape over a nugget; the panel is a row of plates
  under two nuggets.

An HMI set into a desk is still to come; for now an HMI Panel stands beside it.

## 21. HMI Panel

A flat screen one block wide, two pixels deep, with a Cat6 jack under its right corner. Run a
Cat6 from the jack to a controls cabinet, on its PLC port or its internal port, and the panel
finds the cabinet over the cable and shows that PLC's tags the way you lay them out. No
computer, no program: the panel reads and writes tags directly.

**Your first screen, in order.** Have the cabinet from the start of section 20 running.

1. Put the panel on a wall and run a Cat6 from the jack under its right corner to the cabinet's
   jack. Goggles on the panel should name the cabinet; if not, the cable does not reach it.
2. Sneak-right-click the screen for the editor. Pick **Lamp** at the top, click a cell, and on
   the right set its tag to `Y3.1`. Pick **Button**, click another cell, set its tag to `N1`
   and leave it momentary. Press **Apply**.
3. In the PLC, add an **Or** block: wire the `X2.1` Tag into one input and a new Tag `N1` into
   the other, and its output into the `Y3.1` Set tag. Apply. Now the door button or the screen
   button lights the light, and the lamp on the screen shows it either way.

- **Bigger screens.** Panels placed flush on one wall, facing the same way, join into one
  screen the way OpenComputers screens do: a row of panels becomes one wide screen, and rows
  of the same width stacked on each other become one tall one, up to eight by eight. Each
  panel adds eight by eight cells to the grid. The bottom-left panel holds the layout; any
  panel's jack will do for the Cat6, and any panel's face works its buttons. Breaking a
  panel splits the screen back into what still forms rectangles, keeping the layout where
  the bottom-left panel survives.
- **Laying it out.** Sneak-right-click the screen to open the editor. Pick a widget kind at the
  top, click a free cell on the 8 by 8 grid to place it, click a widget to select it and drag it
  about, and set it on the right: its text, the tag it shows or writes, a range for bars and
  setpoints, decimals, width, height and colour. Right-click a widget to remove it. Apply sends
  the layout to the panel.
- **Widgets.** A *Label* is text. A *Value* shows a tag's number next to its label. A *Lamp*
  lights while its tag is nonzero. A *Button* writes its tag: momentary gives a 1 for half a
  second and then a 0, toggle flips it between 0 and 1. A *Bar* fills from min to max. A
  *Setpoint* shows a number with minus and plus that step the tag, kept between min and max.
  A *Gauge* is a needle over an arc from min to max, the arc coloured in three bands the way a
  SCADA gauge is: the first colour up to the first threshold, the second up to the second,
  the third above it, with the value and label under the needle. Two cells tall by default.
  A *Line* runs along its widget, horizontal or vertical by its shape, for drawing pipes,
  wires and flow diagrams; give it a tag and it glows while the tag is nonzero and dims
  otherwise, so a line can show a live feeder. A *Box* is an outlined rectangle with a title
  for grouping. A *Value* on a text tag such as `S1` shows the text.
- **Using it.** The screen on the block shows everything live. Right-click a button on the face
  to press it, the left or right half of a setpoint to step it, and anywhere else to open the
  panel large, where the same widgets work with the mouse.
- **Tags.** Every name the PLC knows: `X1.1`, `Y1.1`, `R1.1`, `V1.run`, `V1.start`, `D3`, `E`,
  `P`, `C1`, `N1`, `AI1.1`, `AO1.1`. A button on `V1.start` starts a drive through its VFD
  module; a setpoint on `AO1.1` or `N5` hands the PLC a number; a lamp on `V1.run` shows it
  running. Network bits are the usual handshake: the panel writes `N1`, the program reads it.
