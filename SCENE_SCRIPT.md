# Scene Script reference

A Scene Script is plain JSON. Everything is in **ticks** (20 = 1 second) and **blocks**, relative to the
spot where you stand when you run the command. Axes: +x east, +z south, +y up. Yaw in degrees
(0 = facing south/+z, 90 = west, -90 = east, 180 = north).

```json
{ "name": "my_scene",
  "actors": [ {...} ],
  "steps":  [ {...} ],
  "camera": [ {...} ] }
```

## actors
| key | meaning |
|---|---|
| `id` | short name used everywhere else (`hero`, `rival`) |
| `label` | name shown in BBS replay list |
| `model` | BBS model id, default `player/steve` / `player/alex` (also `player/steve_bends`, `player/alex_bends`, ...) |
| `texture` | optional, e.g. `assets:textures/my_skin.png` (put the png in BBS's assets folder) |
| `pos` | `[x,z]` or `[x,y,z]` start position |
| `yaw` | start facing |
| `walk_cycle` | `true` to also bake leg/arm swing while walking. Default `false` (BBS animates walking itself) |

## steps (per actor, run one after another; add `"t"` to start at an exact tick)
| do | extra keys |
|---|---|
| `walk_to` / `run_to` | `to`: actor id, `[x,z]` or `[x,y,z]`; or `forward`: N blocks the way it faces; `stop_distance` (when `to` is an actor, default 1.6); `duration` overrides speed |
| `turn` / `turn_around` | `yaw` (absolute), `by` (relative degrees, +right/-left), `to` (face an actor/point), `duration` |
| `wait` | `duration` |
| `pose` | `pose`: name (see below) **or** `bones`: `{"right_arm":[rx,ry,rz]}` in degrees; `duration` (blend), `hold` |
| `aura` | `duration` (default 80), `power` (1 = normal): arms up, shake, levitate, settle |
| `wave`, `punch`, `jump` | `duration` / `height` |
| `look` | `to`: actor or point; turns only the head |
| `teleport` | `to` |

Poses: neutral, arms_up, aura_charge, point, salute, punch, punch_windup, look_down, look_up, crouch, arms_forward, wave, cheer, think.

## camera (shots run one after another; hard cut between shots unless `"blend": true`)
Common keys: `duration`, `fov`, `fov_to`, `ease` (`linear`, `cubic_inout`, `sine_inout`, ...), `height`, `t`.
| shot | keys |
|---|---|
| `static` | `pos`, `look_at` (actor id or point) |
| `orbit` | `target`, `radius`, `from`, `to` (degrees around the target) |
| `push_in` / `pull_back` | `target`, `from`, `to` (distance), `angle` |
| `follow` | `target`, `distance` |
| `two_shot` | `a`, `b`, `side` (1 or -1) |
| `keys` | `keys`: `[{ "t":0, "pos":[x,y,z], "look_at":"hero" | "yaw":..,"pitch":.., "fov":.. }]` |

No camera given => a wide static shot is added.
