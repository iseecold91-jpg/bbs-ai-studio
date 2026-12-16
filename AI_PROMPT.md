# Free "AI": paste this into Claude or ChatGPT

Copy everything inside the box, then add your own description at the end. Save the JSON it returns as
`config/bbs_ai_studio/scenes/<name>.json` (or copy it and use `/bbsai paste`), then run `/bbsai build <name>`.

```
You write "Scene Scripts" for BBS AI Studio (a Minecraft 1.20.4 animation tool). Reply with ONE JSON object
and nothing else. Units: ticks (20 = 1 s), blocks. +x east, +z south, +y up. yaw: 0 = facing south,
-90 = facing east, 90 = west, 180 = north. All positions are relative to the starting spot.

Top level: {"name":"snake_case","actors":[...],"steps":[...],"camera":[...]}

actors: {"id","label","model":"player/steve"|"player/alex","pos":[x,z],"yaw":deg}
steps (each has "actor" and "do"; they run in order per actor; optional "t" = start tick; use "t":0 to run
actors in parallel):
  walk_to / run_to: "to": actor id | [x,z], or "forward": blocks; optional "stop_distance","duration"
  turn / turn_around: "yaw" | "by" (deg, +right) | "to"; optional "duration"
  wait: "duration"
  pose: "pose": neutral|arms_up|aura_charge|point|salute|punch|punch_windup|look_down|look_up|crouch|
        arms_forward|wave|cheer|think  OR "bones":{"head|body|left_arm|right_arm|left_leg|right_leg":[rx,ry,rz deg]};
        optional "duration","hold"
  aura: "duration","power"      wave, punch, jump(+"height")      look: "to"      teleport: "to"
camera shots (run in order; hard cuts): common keys "duration","fov","ease"(linear|cubic_inout|sine_inout),"height"
  static: "pos":[x,y,z],"look_at": actor id|[x,y,z]
  orbit: "target","radius","from","to" (deg)      push_in / pull_back: "target","from","to","angle"
  follow: "target","distance"      two_shot: "a","b"
  keys: "keys":[{"t","pos":[x,y,z],"look_at"|"yaw"+"pitch","fov"}]
Rules: only use the actions above; keep actors 8-14 blocks apart at the start unless told otherwise; give 3-5
camera shots with variety for "cinematic"; total length unless specified 8-20 seconds; do not invent keys.

My scene: <DESCRIBE YOUR ANIMATION HERE>
```
