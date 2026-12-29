# Controls cabinet: pin reference

Every module on the cabinet's DIN rails and every device on its door, with the terminals it
offers in the cabinet view (empty hand on the front). Terminals are drawn along the top and
bottom edges of each module, left to right as listed here, and numbered as on the real device.
A pin that another thing already uses (an input channel a door button is wired to) is drawn
dark and cannot be spliced.

Slots run 1 to 4 along the upper rail and 5 to 8 along the lower, viewer's left first; an
extension's rails continue at 9 and 17. A module's tag in rungs and on computers is its kind's
letters and its slot: `K3` is the contactor in slot 3, `X2.1` channel 1 of the input module in
slot 2.

## Power Supply Module (PSU)

```
       L    N          <- line and neutral in, 50 V or more
    +----------+
    |   PSU    |       DC output set in its settings: 12, 24 or 48 V
    +----------+
       +    -          <- the DC bus: feeds the PLC's + and -, 24 V coils, I/O loads
```

The I/O modules run on the bus internally; nothing else does. The bus `-` is bonded to `N`.
Without a supply with at least 50 V across `L` and `N` the input, output and analog modules,
the VFD Control Module and the relay module read nothing and switch nothing. Coils, timers,
monitors and the drive module are fed by their own terminals and work without one.

## 8-Channel Input Module (DI)

```
      1   2   3   4
    +---------------+
    |      DI       |    a channel is on above 12 V against COM
    +---------------+
      5   6   7   8  COM
```

A door device wired to a channel takes that pin. `X<id>.<channel>` reads it.

## 8-Channel Output Module (DO)

```
      1   2   3   4
    +---------------+
    |      DO       |    a channel sources the bus + while it is on; the load returns to the PSU -
    +---------------+
      5   6   7   8
```

`Y<id>.<channel>` writes it. A pilot light wired to a channel takes that pin.

## 2-Channel Relay Module (RLY)

```
      C1  C2
    +--------+
    |  RLY   |          two dry contacts a computer or the PLC closes: R<id>.1, R<id>.2
    +--------+
      N1  N2
```

`C` is the common, `N` the normally open side. Nothing passes while the bus is dead.

## 4-Channel Analog Input Module (AI)

```
      1   2
    +--------+
    |   AI   |          volts on a channel against COM, or a wired dial's percent: AI<id>.<channel>
    +--------+
      3   4  COM
```

## 4-Channel Analog Output Module (AO)

```
      1   2
    +--------+
    |   AO   |    each channel puts out the written value as volts against COM, within 24 either way
    +--------+
      3   4  COM
```

`AO<id>.<channel>` writes it. A number display spliced across a channel and `COM` shows the
volts; one put on the channel in its settings shows the number itself.

## VFD Control Module (VFD)

```
     +24  DI1  DI2  DI3        <- start, stop, reverse: a contact from +24 to the pin
    +--------------------+
    |        VFD         |      commands a drive block found over the cabinet's Cat6
    +--------------------+
     +10  AI   COM             <- speed: 0 to 10 V on AI; a dial from +10 to COM, wiper on AI
```

`+24` and `COM` are the cabinet bus; `+10` is made from it. In **PLC / Modbus** mode (its
settings) the pins are ignored and `V<id>.start`, `.stop`, `.reverse` and `.speed` from the
PLC or a computer run it. A rising DI1 starts, a rising DI2 stops.

## PLC Module (PLC)

```
      +   -            <- 10 V or more across these or the program does not scan
    +--------+
    |  PLC   |
    +--------+
```

Splice them to the supply's `+` and `-`. Its external network port is the cabinet's left jack.

## Contactor (K)

```
      L1  L2  L3  L4  A1  A2      <- lines in (one pole per Contactor Pole fitted), coil
    +------------------------+
    |           K            |    light: green closed, red overload tripped
    +------------------------+
      T1  T2  T3  T4  13  14      <- motor out, auxiliary contact closed while pulled in
```

The coil pulls in while the volts across `A1`-`A2` are within 70 to 110 % of its rating (24 V
bus, 120 V or 208/240 V, set in its settings) and its rung, if it has one, is true, and no
E-stop is pressed, and its overload relay has not tripped. Tags: `K3` or `K3.13` closed,
`K3.21` the opposite, `K3.OL` tripped, `K3.95`/`K3.96` the overload's NC, `K3.97`/`K3.98` its NO,
`K3.A` the hottest pole's amps, `K3.POLES`; write `K3.RESET` to reset the overload.

An **Overload Relay** clips under the contactor and has no terminals of its own: it reads the
poles' current and trips on a class 10 curve against its full-load amps setting.

## Control Relay (CR)

```
      13  23  31  41  A1  A2
    +------------------------+
    |           CR           |
    +------------------------+
      14  24  32  42
```

`13`-`14` and `23`-`24` close while the coil is pulled in; `31`-`32` and `41`-`42` open. Tags
`CR2`, `CR2.NO`, `CR2.NC`, `CR2.COIL`.

## Timer Relay (TR)

```
      15  25  A1  A2
    +----------------+
    |       TR       |   mode: on delay, off delay, interval, flasher; time in seconds
    +----------------+
      18  26
```

The rung (or the coil's terminals alone) is the timer's input; `15`-`18` closes and `25`-`26`
opens when it times out. Tags `TR1`, `TR1.NO`, `TR1.NC`, `TR1.IN`, `TR1.ELAPSED`.

## Voltage Monitor (VM)

```
      L1  L2  L3  N
    +----------------+
    |       VM       |   nominal 120/208/240/277/480 V, under %, over %, delay s
    +----------------+
      11  14  21  22
```

Reads each phase against `N`, or phase to phase (`L1`-`L2`, `L2`-`L3`, `L3`-`L1`) as set, and
closes `11`-`14` (opens `21`-`22`) once every phase it sees has sat inside the window for the
delay. It trips on whichever of under voltage, over voltage and a lost phase are ticked, and,
with the AC fork and all three phases, on the phase order if one is chosen. Tags `VM4`,
`VM4.NO`, `VM4.NC`, `VM4.V` the lowest phase, `VM4.FAULT` (0 fine, 1 under, 2 over, 3
sequence, 4 lost phase).

## Drive Module (DRV), two slots

```
      L1  L2  L3   +24  DI1  DI2  DI3        (stock Power Grid: L+  L-)
    +----------------------------------+
    |               DRV                |     min/max, rated V at Hz, ramp per second
    +----------------------------------+
      U   V   W    +10  AI   COM             (stock Power Grid: M+  M-)
```

The lines and the motor are on its first slot, the control pins on its second. `+24` and
`+10` are made from the drive's own line input, so a dead drive has dead controls. Start is a
contact from `+24` to `DI1`, stop to `DI2`, reverse to `DI3`; speed is 0 to 10 V on `AI`
against `COM`, so a Speed Dial goes `+` to `+10`, `-` to `COM`, `W` to `AI`. In **PLC /
Modbus** mode the pins are ignored and the PLC or a computer runs it. Tags `V<id>.run`,
`.start`, `.stop`, `.reverse`, `.speed`, `.mode`, `.hz`, `.out`, `.amps`, `.in`.

## The bus wire and module IDs

Every module has an ID, 1 to 99, set in the cabinet view: the number in its tags (`X3.1`, `K3`,
`V3.RUN`), its slot number until changed. The PLC and every module it runs over a bus (DI, DO,
RLY, AI, AO, VFD, DRV, the ship and reactor instruments) have `IN` and `OUT` at the end of
their bottom row:

```
    +--------+
    |  PLC   |
    +--------+
             IN  OUT      <- splice OUT to the first module's IN, its OUT to the next one's IN
```

A PLC runs only the modules chained to its bus; a module on no bus answers no PLC. Until any bus
wire is spliced in the cabinet every PLC runs every module. Contactors, relays, timers and
monitors have no bus terminals and answer every PLC, as they do the rungs. Two PLCs each have
their own program.

## Door devices

Every door device but the clock is wired by hand: it has terminals on its own cell,
listed along the top of the cell in the cabinet view, and splices into any circuit. A button
that should reach the PLC goes from the supply's `+` through its contact into an input module's
channel, with the module's `COM` on the supply's `-`; a pilot light on a PLC output goes from
the output module's channel to the supply's `-`.

| Device | Terminals | What they do |
| --- | --- | --- |
| Momentary, Up, Down button | `1`, `2` | closed for half a second when pressed |
| Toggle button | `1`, `2` | closed while on |
| E-Stop | `1`, `2` | closed until pressed, open while latched |
| Selector switch | `C`, `L`, `R` | `C`-`L` closed in the left position, `C`-`R` in the right, neither in the centre |
| Pilot light, Buzzer | `A1`, `A2` | lit, or sounding, at 5 V or more across them (5 kΩ) |
| Lamp in a button's cap | `X1`, `X2` | on a momentary, up, down or toggle button whose backlight is set to *wired by hand*: lit at 5 V or more |
| Speed dial | `+`, `W`, `-` | a 10 kΩ potentiometer: `W` is the knob's share of the volts between `+` and `-` |
| Number display, Gauge, Bar gauge | `+`, `-` | a voltmeter: shows the volts across them scaled so 10 V is full scale (a wrench cycles 10, 100, 1000, 10000) |

The `<` `>` beside a device in the cabinet view lay these splices for a channel, or take them
off: the splices are real and can be cut in the splice view.

A pressed device still reads as `D<cell>` in rungs and to computers whichever way it is wired.

## Examples

**Start/stop station on a 120 V coil, no rung.** Line to the Start button's `1`; Start's `2` to
Stop's `1`; Stop's `2` to the contactor's `A1`; `A2` to neutral; the contactor's `13` to Start's
`1` and `14` to Start's `2`, so it seals itself in. Set Start and Stop to *wired by hand*, the
E-stop too, in series ahead of Start.

**The same with a rung.** Feed `A1`-`A2` straight from line and neutral, leave the buttons on
an input module's channels, and give the contactor the rung `(D1 | K1.13) & !D2`.

**Running light.** A pilot light wired by hand with `A1` on the contactor's `T1` and `A2` on
neutral lights whenever the motor has power.
