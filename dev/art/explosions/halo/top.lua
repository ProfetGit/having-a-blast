-- Smoke Halo seen from straight above: the same 44 frames and the same model as halo.lua, frame i = the same instant.
-- A white-hot flash with jagged spikes fills out into a fireball that opens into a ring of rolling smoke around an open
-- centre, which comes apart into uneven arcs.
-- Run: aseprite -b --script-param out=<dir> --script top.lua   (writes <dir>/top.aseprite; needs lib.lua beside it)
-- 10 px = 1 block, canvas 128x128, centre (64, 64) = blast centre.
local DIR = debug.getinfo(1, "S").source:match("^@(.*[/\\])") or "./"
local L = dofile(DIR .. "lib.lua")
local OUT = app.params["out"] or "."
local W, H, CX, CY = 128, 128, 64, 64
local C = L.canvas(W, H)

local function body(f, tau, buf)
  local list, st = L.model(f)
  if #list == 0 then return end
  local shapes = {}
  for i, s in ipairs(list) do
    local discs = {}
    for _, d in ipairs(s.discs) do discs[#discs + 1] = {CX + d.x, CY + d.z, d.r} end
    local layer = s.layer
    -- seen from above, the higher billows of the fireball lie on top
    if s.plug then layer = 0.8 + s.y * 0.004 end
    shapes[#shapes + 1] = { discs = discs, hi = s.hi, life = s.life, link = s.link, core = s.core, i = s.i, m = s.m,
                            plug = s.plug, dull = s.dull, piece = s.piece, px = (not s.core) and s.x or nil,
                            pz = (not s.core) and s.z or nil, layer = layer,
                            depth = s.link and 0 or (s.x + s.z), n = i }
  end
  -- bridges first, then the thin stretches, then the big masses; lower right under upper left
  local z, depth = {}, {}
  for _, s in ipairs(shapes) do
    if s.m then
      z[s.m] = z[s.m] or s.layer
      depth[s.m] = math.max(depth[s.m] or -999, s.depth)
    end
  end
  for _, s in ipairs(shapes) do
    if s.m then s.layer, s.depth = z[s.m], depth[s.m] end
  end
  table.sort(shapes, function(a, b)
    if a.layer ~= b.layer then return a.layer < b.layer end
    if a.depth ~= b.depth then return a.depth > b.depth end
    return a.n < b.n
  end)
  local bites
  shapes, bites = L.draw_in(shapes, st, f, function(c)
    local th = math.rad(c.a)
    local ox, oy = math.cos(th), math.sin(th)
    return CX + c.x, CY + c.z, ox, oy, -oy, ox
  end)
  if #shapes == 0 then return end
  local radius = 0
  for _, c in pairs(st) do radius = math.max(radius, c.R) end
  local view = { side = false, cx = CX, cy = CY, hx = CX - 2, hy = CY - 2, radius = radius, hole = radius }
  local own, groups = L.paint(C, buf, shapes, tau, view)
  L.fire_detail(C, buf, tau, view,
    { {-2, -2, 10}, {-10, 3, 7}, {5, -9, 5.5}, {5, 5, 5}, {9, 0, 4} },
    { {11, -9, 8.5}, {13, 10, 7}, {-4, 15, 8}, {-17, -4, 6}, {0, -18, 5} })
  L.finish(C, buf, own, groups, tau, view)
  for _, b in ipairs(bites) do C.each_px({b}, function(_, _, k) buf[k] = nil end) end
  L.pale_rim(C, buf, tau)
end

-- {angle (deg, 0 = right, 90 = down), length, half angle, kink, fork}: no two alike, no even spacing
local SPIKES = {
  {-168, 55, 13,  3}, {-141, 37,  9, -3, true}, {-108, 59, 11, -3}, {-80, 40,  9,  3}, {-45, 62, 13,  2, true},
  { -13, 39,  9, -2}, {  19, 56, 13,  3}, {  52, 37, 10, -3, true}, { 84, 60, 11, -2}, { 120, 42, 12,  3},
  { 153, 52, 10, -3, true},
}
-- {angle, reach, life, thick, start}
local STREAKS = {
  {-170, 61, 7.0, 2, 22}, {-152, 50, 4.5, 1, 20}, {-94, 60, 6.5, 2, 22}, {-62, 63, 5.5, 2, 24},
  { -51, 49, 4.0, 1, 22}, {   4, 62, 7.0, 2, 24}, { 69, 61, 5.0, 2, 24}, { 104, 54, 6.5, 2, 22},
  { 142, 60, 4.5, 1, 20},
}
local CHUNKS = { {-126, 62, 5.5, 3.2, 0}, {-27, 60, 4.5, 2.6, 0}, {37, 63, 6.0, 3.4, 0}, {119, 59, 5.0, 3.0, 0} }

local frames = {}
for f = 0, L.NFRAMES - 1 do
  local tau = f * 0.5
  local spikes, flung, ring = {}, {}, {}
  L.spikes(C, spikes, f, CX, CY, SPIKES, 27)
  C.cleanup(spikes, 6)
  L.streaks(C, flung, tau, CX, CY, STREAKS, 0)
  L.chunks(C, flung, tau, CX, CY, CHUNKS)
  body(f, tau, ring)
  -- the first two drawings: the white heat breaks out past the fireball in jagged tongues
  if f < 2 then L.spikes(C, ring, f, CX, CY, SPIKES, 27, true) end
  C.despeckle(ring, (tau < 1.25) and 7 or ((tau < 6.5) and 34 or 14))
  C.cleanup(ring, (f > L.SHRINK_FROM) and 30 or 16)
  if f > L.SHRINK_FROM then C.whiskers(ring); C.cleanup(ring, 20) end
  C.polish({ spikes, flung, ring })
  frames[#frames + 1] = { spikes, flung, ring }
end
L.save(OUT .. "/top.aseprite", W, H, {"spikes", "flung", "ring"}, frames, "halo_top")
