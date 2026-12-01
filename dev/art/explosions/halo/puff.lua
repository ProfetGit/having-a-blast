-- Smoke Halo shockwave puffs: one round puff of dust living its life, in three sizes side by side. The mod stands
-- many of them (facing the camera) along the shockwave's front, each starting and ending on its own, so the front
-- rolls instead of switching pictures. Grows, churns, then draws in to a small round puff.
-- Run: aseprite -b --script-param out=<dir> --script puff.lua   (writes <dir>/puff.aseprite; needs lib.lua beside it)
-- 10 px = 1 block; canvas 72x24 = three 24x24 cells, the dust sits just above each cell's bottom.
local DIR = debug.getinfo(1, "S").source:match("^@(.*[/\\])") or "./"
local L = dofile(DIR .. "lib.lua")
local OUT = app.params["out"] or "."
local CELL, SIZES = 24, { 1.0, 0.8, 0.62 }
local clamp = L.clamp

-- per stage: overall size, how far the lobes have drifted apart, lobe size. It draws in as one round puff: bits
-- breaking off read as pebbles and little grey squares on the grass in game.
local STAGES = {
  { 0.55, 0.0, 1.00 }, { 0.80, 0.0, 1.00 }, { 0.95, 0.0, 1.00 }, { 1.00, 0.0, 1.00 }, { 1.00, 0.04, 1.00 },
  { 0.94, 0.07, 1.00 }, { 0.86, 0.08, 0.98 }, { 0.76, 0.08, 0.96 }, { 0.66, 0.06, 0.94 }, { 0.54, 0.04, 0.92 },
}
-- lobes: x, y from the cell's middle-bottom, radius, the stage it is gone
local LOBES = {
  { 0, -9, 7.0, 11 }, { -5.5, -6, 5.0, 11 }, { 5.8, -5.5, 4.6, 9 }, { 2.5, -12.5, 4.2, 8 }, { -2, -4, 5.2, 7 },
}

local frames = {}
for stage, s in ipairs(STAGES) do
  local size, apart, thin = s[1], s[2], s[3]
  local picture = {}
  for v, vs in ipairs(SIZES) do
    local C = L.canvas(CELL + 2, CELL + 2)
    local mass = {}
    for n, l in ipairs(LOBES) do
      if stage < l[4] then
        local k = size * vs
        local roll = stage * 0.7 + n * 1.9 + v * 2.3
        local x = 13 + (l[1] * (1 + apart * 0.8) + math.sin(roll) * 0.8) * k * ((v == 2) and -1 or 1)
        local y = 23 + (l[2] * (1 + apart * 0.25) + math.cos(roll * 1.2) * 0.6) * k
        local r = math.max(2.9, l[3] * k * thin)
        mass[#mass + 1] = { x, y, r }
      end
    end
    local buf = {}
    C.each_px(mass, function(x, y, i)
      local c = "C"
      -- lit from the upper left; warm grey on the shadow side and along the bottom
      if not C.in_any(mass, x, y, -2.2 * vs, -2.4 * vs) then c = "G"
      elseif not C.in_any(mass, x, y, 1.0, 2.4 * vs) then c = "W" end
      buf[i] = c
    end)
    C.despeckle(buf, 5)
    C.cleanup(buf, 8, true)
    for y = 0, CELL - 1 do
      for x = 0, CELL - 1 do
        local c = buf[C.idx(x + 1, y + 1)]
        if c then picture[y * CELL * 3 + (v - 1) * CELL + x] = c end
      end
    end
  end
  frames[#frames + 1] = { picture }
end
L.save(OUT .. "/puff.aseprite", CELL * 3, CELL, { "puff" }, frames, "halo_puff")
