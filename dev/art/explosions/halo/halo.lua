-- Smoke Halo (v3), side view on an upright card: a white-hot flash with jagged spikes, a fast roiling fireball that
-- throws burning streaks, which opens into a rising ring of rolling smoke that breaks into arcs.
-- Run: aseprite -b --script-param out=<dir> --script halo.lua   (writes <dir>/halo.aseprite; needs lib.lua beside it)
-- 10 px = 1 block, canvas 128x128, anchor (64, 124) = TNT centre-bottom on the ground. The ring is seen a little from
-- above, so its hole is open (sky through it) with the back puffs above the hole.
local DIR = debug.getinfo(1, "S").source:match("^@(.*[/\\])") or "./"
local L = dofile(DIR .. "lib.lua")
local OUT = app.params["out"] or "."
local W, H, AX, AY = 128, 128, 64, 124
local C = L.canvas(W, H)
local round, lerp, clamp, key = L.round, L.lerp, L.clamp, L.key
local TILT = -0.045   -- the whole ring sits a little tilted, so nothing lines up into a level row

-- ---------------------------------------------------------------- fireball and ring
-- upper bumps on the puffs, which the ground-plane model has no reason to carry   {x, y, size} in puff radii
local BUMPS = { { {-0.42, -0.62, 0.56}, {0.5, -0.45, 0.48} }, { {0.2, -0.72, 0.5} }, { {-0.55, -0.4, 0.46}, {0.3, -0.66, 0.54} },
                { {0.45, -0.58, 0.52}, {-0.2, -0.75, 0.42} } }

local function body(f, tau, buf)
  local list, st = L.model(f)
  if #list == 0 then return end
  local h, S = L.height(tau), L.flat(tau)
  local function project(x, z, y)
    return AX + x, AY - h - y + z * S + x * TILT
  end
  local shapes = {}
  for _, s in ipairs(list) do
    local discs = {}
    for _, d in ipairs(s.discs) do
      local sx, sy = project(d.x, d.z, d.y)
      -- seen from the side the smoke tube reads fatter than from above: it slims as the fire turns to smoke
      discs[#discs + 1] = {sx, sy, d.r * key({ {5, 1.0}, {9, 0.9} }, tau)}
    end
    if not s.link and not s.core and s.i and not s.plug and s.life >= 0.8 then
      local m = discs[1]
      for bi, b in ipairs(BUMPS[(s.i % #BUMPS) + 1]) do
        local ph = f * 2 * math.pi / (10 + (s.i + bi) % 5) + s.i * 1.9 + bi * 2.7
        local r = m[3] * b[3] * (1 + 0.18 * math.sin(ph)) * clamp((tau - 1) / 2, 0, 1) * clamp((s.life - 0.8) * 5, 0, 1)
        if r >= 2.3 then
          discs[#discs + 1] = {m[1] + (b[1] + 0.12 * math.cos(ph)) * m[3], m[2] + (b[2] + 0.08 * math.sin(ph)) * m[3], r}
        end
      end
    end
    local n = { discs = discs, hi = s.hi, life = s.life, link = s.link, core = s.core, i = s.i, m = s.m, plug = s.plug,
                dull = s.dull, piece = s.piece, px = (not s.core) and s.x or nil, pz = (not s.core) and s.z or nil }
    -- paint order: far side first; the bridges sit behind their neighbours, the flash in front of everything
    local depth = s.z
    if s.link then depth = s.z - 14 end
    if s.plug then depth = s.z * 0.6 + s.y * 0.1 end
    if s.core then depth = (tau < 0.75) and 100 or 2 end
    n.depth = depth
    shapes[#shapes + 1] = n
  end
  -- a mass is painted where its middle is
  local sum, cnt = {}, {}
  for _, s in ipairs(shapes) do
    if s.m then sum[s.m] = (sum[s.m] or 0) + s.depth; cnt[s.m] = (cnt[s.m] or 0) + 1 end
  end
  for i, s in ipairs(shapes) do
    if s.m then s.depth = sum[s.m] / cnt[s.m] end
    s.n = i
  end
  table.sort(shapes, function(a, b)
    if a.depth ~= b.depth then return a.depth < b.depth end
    return a.n < b.n
  end)
  local bites
  shapes, bites = L.draw_in(shapes, st, f, function(c)
    local sx, sy = project(c.x, c.z, c.y)
    local th = math.rad(c.a)
    local tx, ty = -math.sin(th), math.cos(th) * S + TILT * -math.sin(th)
    local l = math.sqrt(tx * tx + ty * ty); tx, ty = tx / l, ty / l
    local ox, oy = ty, -tx
    if ox * math.cos(th) + oy * math.sin(th) * S < 0 then ox, oy = -ox, -oy end
    return sx, sy, ox, oy, tx, ty
  end, { [2] = 32, [5] = 31 })
  if #shapes == 0 then return end
  local radius = 0
  for _, c in pairs(st) do radius = math.max(radius, c.R) end
  local view = { side = true, cx = AX, cy = AY - h - 4, hx = AX - 2, hy = AY - h - 6, radius = radius,
                 hole = (tau < 5) and radius or radius * 0.6 }
  local own, groups = L.paint(C, buf, shapes, tau, view)
  L.fire_detail(C, buf, tau, view,
    { {-3, -3, 10}, {-11, 3, 7}, {6, -9, 5.5}, {5, 5, 5}, {11, -1, 4} },
    { {11, -7, 8}, {13, 8, 7}, {-5, 12, 7.5}, {-18, -3, 6}, {1, -17, 5.5} })
  L.finish(C, buf, own, groups, tau, view)
  for _, b in ipairs(bites) do C.each_px({b}, function(_, _, k) buf[k] = nil end) end
  L.pale_rim(C, buf, tau)
  -- nothing is drawn under the ground
  for k in pairs(buf) do if k // W >= AY then buf[k] = nil end end
end

-- ---------------------------------------------------------------- flash, streaks, burning chunks
-- {angle (deg, -90 = straight up), length, half angle, kink, fork}: uneven, heavier up and to the sides
local SPIKES = {
  {-180, 49, 13,  2}, {-160, 35,  9, -3, true}, {-136, 59, 12, -3}, {-115, 41,  8,  3}, { -96, 56, 11,  2, true},
  { -72, 39,  9, -3}, { -49, 62, 12,  3}, { -27, 37,  9, -2, true}, {  -4, 54, 12, -3}, {  22, 32, 12,  2},
  {  60, 20, 18,  0}, { 119, 22, 18,  0}, { 154, 33, 12, -2, true},
}
local STREAKS = {
  {-172, 62, 7.0, 2, 22}, {-158, 49, 4.5, 1, 20}, {-133, 66, 6.5, 2, 24}, {-106, 70, 5.5, 2, 24},
  { -88, 55, 4.0, 1, 22}, { -52, 68, 7.0, 2, 24}, { -40, 52, 4.5, 1, 22}, {  -8, 63, 6.0, 2, 20},
  {  13, 47, 5.0, 2, 18}, { 168, 54, 6.0, 2, 20},
}
local CHUNKS = { {-157, 63, 5.5, 3.2, 0.9}, {-116, 70, 4.5, 2.6, 0.7}, {-52, 74, 5.0, 3.0, 0.75}, {-7, 60, 5.5, 3.4, 0.9} }

-- ---------------------------------------------------------------- build the sprite
local frames = {}
for f = 0, L.NFRAMES - 1 do
  local tau = f * 0.5
  local spikes, flung, ring = {}, {}, {}
  L.spikes(C, spikes, f, AX, AY - L.height(tau) - 2, SPIKES, 26, false, true)
  for k in pairs(spikes) do if k // W >= AY - 1 then spikes[k] = nil end end
  C.cleanup(spikes, 6)
  L.streaks(C, flung, tau, AX, AY - 28, STREAKS, 0.3, 20)
  L.chunks(C, flung, tau, AX, AY - 36, CHUNKS, 22)
  body(f, tau, ring)
  -- the first two drawings: the white heat breaks out past the fireball in jagged tongues
  if f < 2 then
    L.spikes(C, ring, f, AX, AY - L.height(tau) - 2, SPIKES, 26, true, true)
    for k in pairs(ring) do if k // W >= AY then ring[k] = nil end end
  end
  C.despeckle(ring, (tau < 1.25) and 7 or ((tau < 6.5) and 34 or 14))
  C.cleanup(ring, (f > L.SHRINK_FROM) and 30 or 16)
  if f > L.SHRINK_FROM then C.whiskers(ring); C.cleanup(ring, 20) end
  C.polish({ spikes, flung, ring })
  frames[#frames + 1] = { spikes, flung, ring }
end
L.save(OUT .. "/halo.aseprite", W, H, {"spikes", "flung", "ring"}, frames, "halo")
