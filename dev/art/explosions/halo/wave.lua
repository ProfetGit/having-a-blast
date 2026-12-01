-- Smoke Halo shockwave, seen straight from above; the mod lays it flat on the ground at the blast. A thick white
-- pressure front with a billowing cream inside edge races out with a hard ease-out, necks, and by tick 4 has burst into
-- a few chunky dust puffs far out, which shrink away. Its own timing: 17 drawings of half a tick, the last one empty
-- (lip.lua, the dust standing up along the front, uses the same drawings).
-- Run: aseprite -b --script-param out=<dir> --script wave.lua   (writes <dir>/wave.aseprite; needs lib.lua beside it)
-- 10 px = 1 block, canvas 176x176, centre (88, 88).
local DIR = debug.getinfo(1, "S").source:match("^@(.*[/\\])") or "./"
local L = dofile(DIR .. "lib.lua")
local OUT = app.params["out"] or "."
local W, H, CX, CY = 176, 176, 88, 88
local NFRAMES = 17
local C = L.canvas(W, H)
local clamp, lerp, key = L.clamp, L.lerp, L.key
local EDGE = 86.4   -- nothing is drawn farther from the centre than this

-- per drawing: outer radius; thickness of the front while it holds together (drawings 0-7)
local RADIUS = { 11, 18, 34, 47, 57.5, 66, 73, 78, 81.5, 82.6, 83.4, 84, 84.5, 84.9, 85.2, 85.4 }
local THICK  = {  9, 14, 18.5, 18.5, 17, 15.5, 14, 12.5 }

local seed = 1177
local function rnd() seed = (seed * 1103515245 + 12345) % 2147483648; return seed / 2147483648 end

-- the front is no compass circle: two slow swells, a few shallow ripples, places that lunge ahead, uneven dust heads
local function swell(a)
  local t = math.rad(a)
  return 0.019 * math.sin(2 * t + 0.7) + 0.014 * math.sin(3 * t + 3.9) + 0.007 * math.sin(7 * t + 1.9)
end
local function body_noise(a)
  local t = math.rad(a)
  return clamp(0.5 + 0.34 * math.sin(3 * t + 5.1) + 0.22 * math.sin(5 * t + 1.2) + 0.14 * math.sin(8 * t + 2.8), 0, 1)
end
local function tone_noise(a)
  local t = math.rad(a)
  return 0.5 + 0.3 * math.sin(4 * t + 0.4) + 0.2 * math.sin(7 * t + 4.4)
end
local function adiff(a, b) return math.abs((a - b + 540) % 360 - 180) end

local JETS = { { 31, 15, 5.5 }, { 112, 9, 3.5 }, { 167, 20, 4.5 }, { 249, 11, 6.0 }, { 316, 17, 3.5 } }
local HEADS, CLUMPS = {}, {}
do
  local a = 4
  while a < 356 do
    HEADS[#HEADS + 1] = { a = a, w = 4 + rnd() * 9, h = 0.6 + rnd() * 2.8 }
    a = a + 10 + rnd() * 28
  end
  -- billows dragging behind the front, in bunches with bare stretches between
  a = 6
  while a < 354 do
    local bunch = 1 + math.floor(rnd() * 3.2)
    for i = 1, bunch do
      CLUMPS[#CLUMPS + 1] = { a = a + (i - 1) * (3 + rnd() * 10), back = rnd() * rnd() * 0.8,
                              r = 3.2 + rnd() * 4.6 * ((i == 1) and 1 or 0.7) }
    end
    a = a + bunch * 6 + 6 + rnd() * rnd() * 34
  end
end

-- the puffs the front bursts into: {angle, size px, the drawing it is gone, lean (which flank is the longer)}
local PUFFS = {
  {  14, 7.2, 14,  1 }, {  55, 5.6, 12, -1 }, {  93, 6.8, 13,  1 }, { 137, 7.4, 15, -1 }, { 181, 5.6, 12,  1 },
  { 214, 6.9, 16, -1 }, { 262, 7.3, 12,  1 }, { 302, 5.5, 11, -1 }, { 338, 6.4, 13,  1 },
}

local function front(a, f)
  local head = 0
  for _, h in ipairs(HEADS) do
    local u = adiff(a, h.a) / h.w
    if u < 1 then head = math.max(head, h.h * math.sqrt(1 - u * u)) end
  end
  local jet = 0
  for _, j in ipairs(JETS) do
    local u = adiff(a, j[1]) / j[2]
    if u < 1 then jet = math.max(jet, j[3] * (1 - u) ^ 1.3) end
  end
  local wild = key({ {0, 0.8}, {2, 1.55}, {5, 1.4}, {7, 0.9} }, f)
  local R = RADIUS[f + 1]
  local ro = R * (1 + swell(a) * wild) + head * key({ {0, 0.4}, {2, 1.35}, {5, 1.1}, {7, 0.6} }, f)
             + jet * key({ {0, 0.3}, {2, 1.0}, {5, 0.8}, {7, 0.3} }, f)
  local th = THICK[f + 1] * (0.68 + 0.62 * body_noise(a))
  if f <= 1 then th = THICK[f + 1] * (0.85 + 0.3 * body_noise(a)) end
  return math.min(ro, EDGE), th
end

-- how much of the front is left at angle a while it necks and tears (drawings 5-7): 1 = at a coming puff
local function hold(a, f)
  if f < 5 then return 1 end
  local near = 0
  for _, p in ipairs(PUFFS) do
    local reach = math.deg(p[2] * 1.9 / 76)
    near = math.max(near, clamp(1 - (adiff(a, p[1]) - reach) / 9, 0, 1))
  end
  local keep = ({ [5] = 0.82, [6] = 0.55, [7] = 0.0 })[f]
  return keep + (1 - keep) * near
end

local function draw_front(f, buf)
  local blobs = {}
  if f >= 2 then
    for _, c in ipairs(CLUMPS) do
      local h = hold(c.a, f)
      local ro, th = front(c.a, f)
      local r = c.r * key({ {2, 0.9}, {4, 1.0}, {6, 0.8}, {7, 0.6} }, f) * h
      if r >= 2.6 and h > 0.7 then
        local at = ro - th * h - c.back * r
        local t = math.rad(c.a)
        blobs[#blobs + 1] = { CX + math.cos(t) * at - 0.5, CY + math.sin(t) * at - 0.5, r }
      end
    end
  end
  for y = 1, H - 2 do
    for x = 1, W - 2 do
      local dx, dy = x + 0.5 - CX, y + 0.5 - CY
      local r = math.sqrt(dx * dx + dy * dy)
      local a = math.deg(math.atan(dy, dx)) % 360
      local ro, th = front(a, f)
      local h = hold(a, f)
      -- no hairlines: where the front gets thinner than a few pixels it is torn through
      local left = th * h
      if left >= 6 and r <= ro - (1 - h) * th * 0.2 and r >= ro - (1 - h) * th * 0.2 - left then
        local d = (ro - r) / th
        local white = (f <= 1) and 0.8 or (key({ {2, 0.34}, {5, 0.24}, {7, 0.12} }, f) + 0.46 * tone_noise(a))
        buf[C.idx(x, y)] = (d < white) and "W" or "C"
      end
    end
  end
  for _, b in ipairs(blobs) do
    C.each_px({b}, function(x, y, k)
      if buf[k] then return end
      local dx, dy = x + 0.5 - CX, y + 0.5 - CY
      local ro, th = front(math.deg(math.atan(dy, dx)) % 360, f)
      if math.sqrt(dx * dx + dy * dy) < ro - th * 0.4 then buf[k] = "C" end
    end)
  end
end

local function draw_puffs(f, buf)
  if f < 7 then return end
  local R = RADIUS[f + 1]
  for n, p in ipairs(PUFFS) do
    local a, size, gone, lean = p[1], p[2], p[3], p[4]
    if f < gone then
      -- 0 when the front has just burst, 1 in the puff's last drawing
      local u = clamp((f - 8) / math.max(1, gone - 1 - 8), 0, 1)
      -- it shrinks in thickness faster than in length, so it ends as a short torn wisp and never as a ball
      local r = size * ((f == 7) and 0.95 or (1 - 0.38 * u))
      local long = 1 - 0.18 * u
      local at = math.min(R - r * 0.45, EDGE - r * 1.1)
      local t = math.rad(a)
      local ux, uy = math.cos(t), math.sin(t)
      local px, py = -uy, ux
      local function disc(along, out, rr)
        return { CX + px * along + ux * (at + out) - 0.5, CY + py * along + uy * (at + out) - 0.5, math.max(2.5, rr) }
      end
      local l = size * long
      -- a squat cluster drawn out along the front: a heart, two unequal flanks, a tip trailing off the longer one
      local discs = { disc(0, r * 0.12, r * 0.92),
                      disc(l * 1.1 * lean, -r * 0.2, r * 0.74),
                      disc(-l * 0.95 * lean, r * 0.02, r * 0.58),
                      disc(l * 1.8 * lean, -r * 0.5, r * 0.46),
                      disc(l * 0.45 * lean, r * 0.35, r * 0.56) }
      -- the last two drawings keep only the heart and its longer flank: small and oblong, then gone
      local left = gone - 1 - f
      if left < 2 then
        discs = { disc(-l * 0.2 * lean, 0, r * ((left == 0) and 0.64 or 0.8)),
                  disc(l * 0.6 * lean, -r * 0.1, r * ((left == 0) and 0.52 or 0.68)),
                  disc(l * 1.2 * lean, -r * 0.3, r * ((left == 0) and 0.42 or 0.5)) }
      end
      C.each_px(discs, function(x, y, k)
        local dx, dy = x + 0.5 - CX, y + 0.5 - CY
        if dx * dx + dy * dy > EDGE * EDGE then return end
        local c = "C"
        local k2 = math.max(1.5, r * 0.42)
        if f > 7 and u < 0.7 and not C.in_any(discs, x, y, -k2 * 0.65, -k2 * 0.65) then c = "G"
        elseif not C.in_any(discs, x, y, k2 * 0.75, k2 * 0.85) then c = "W" end
        buf[k] = c
      end)
    end
  end
end

local frames = {}
for f = 0, NFRAMES - 1 do
  local buf = {}
  if f < #RADIUS then
    if f <= 7 then draw_front(f, buf) end
    draw_puffs(f, buf)
  end
  C.despeckle(buf, 6)
  C.cleanup(buf, 14, true)
  C.polish({ buf })
  frames[#frames + 1] = { buf }
end
L.save(OUT .. "/wave.aseprite", W, H, {"wave"}, frames, "halo_wave")
