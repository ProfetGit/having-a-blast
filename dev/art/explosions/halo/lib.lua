-- Smoke Halo, shared by halo.lua (side), top.lua (from above) and wave.lua (shockwave): palette, one model of the
-- fireball and its smoke ring in ground-plane coordinates (x right, z toward the side camera, y up), and the cel
-- painter. Both views draw the same shapes at the same instants, so their diameters match frame for frame.
-- 10 px = 1 block. Light from the top left, flat bands, binary alpha, 8 colours.
local M = {}

M.PAL = {
  W = {255, 248, 222},  -- white-hot
  Y = {255, 214, 102},  -- pale yellow
  O = {242, 136, 44},   -- orange
  R = {196, 66, 32},    -- red-orange
  C = {238, 228, 204},  -- cream smoke (lit)
  G = {184, 168, 150},  -- warm grey
  K = {128, 126, 140},  -- cool grey
  S = {76, 78, 98},     -- slate (shadow)
}
M.NFRAMES = 44

local function round(v) return math.floor(v + 0.5) end
local function lerp(a, b, u) return a + (b - a) * u end
local function clamp(v, a, b) return math.max(a, math.min(b, v)) end
local function key(keys, t)
  if t <= keys[1][1] then return keys[1][2] end
  for i = 1, #keys - 1 do
    local a, b = keys[i], keys[i + 1]
    if t <= b[1] then return lerp(a[2], b[2], (t - a[1]) / (b[1] - a[1])) end
  end
  return keys[#keys][2]
end
M.round, M.lerp, M.clamp, M.key = round, lerp, clamp, key

-- ================================================================ a pixel buffer
function M.canvas(W, H)
  local C = { W = W, H = H }

  local function idx(x, y) return y * W + x end
  C.idx = idx

  local function in_disc(d, x, y, dx, dy)
    local r = d[3]
    if r < 2.3 then return false end
    local ex, ey = x - (d[1] + dx), y - (d[2] + dy)
    return ex * ex + ey * ey <= r * r + r * ((r < 3.5) and 0.25 or 0.4)
  end
  C.in_disc = in_disc

  function C.in_any(discs, x, y, dx, dy)
    for _, d in ipairs(discs) do if in_disc(d, x, y, dx, dy) then return true end end
    return false
  end

  function C.each_px(discs, fn)
    for _, d in ipairs(discs) do
      local rr = math.ceil(d[3]) + 1
      local cx, cy = math.floor(d[1]), math.floor(d[2])
      for y = cy - rr, cy + rr + 1 do
        for x = cx - rr, cx + rr + 1 do
          if x >= 1 and x < W - 1 and y >= 1 and y < H - 1 and in_disc(d, x, y, 0, 0) then fn(x, y, idx(x, y)) end
        end
      end
    end
  end

  function C.line(buf, x0, y0, x1, y1, col)
    local n = math.max(1, math.ceil(math.max(math.abs(x1 - x0), math.abs(y1 - y0))))
    for i = 0, n do
      local x, y = round(lerp(x0, x1, i / n)), round(lerp(y0, y1, i / n))
      if x >= 1 and x < W - 1 and y >= 1 and y < H - 1 then buf[idx(x, y)] = col end
    end
  end

  -- fill a polygon {{x, y}, ...}; colour_at(x, y) gives each pixel's tone
  function C.polygon(buf, pts, colour_at)
    local x0, x1, y0, y1 = W, 0, H, 0
    for _, p in ipairs(pts) do
      x0, x1 = math.min(x0, p[1]), math.max(x1, p[1])
      y0, y1 = math.min(y0, p[2]), math.max(y1, p[2])
    end
    for y = math.max(1, math.floor(y0)), math.min(H - 2, math.ceil(y1)) do
      for x = math.max(1, math.floor(x0)), math.min(W - 2, math.ceil(x1)) do
        local inside = false
        local j = #pts
        for i = 1, #pts do
          local a, b = pts[i], pts[j]
          if (a[2] > y) ~= (b[2] > y) and x < (b[1] - a[1]) * (y - a[2]) / (b[2] - a[2]) + a[1] then inside = not inside end
          j = i
        end
        if inside then buf[idx(x, y)] = colour_at(x, y) end
      end
    end
  end

  -- small enclosed holes close, so the flash opens as one clean hole and never as a scatter of pinholes
  function C.fill_holes(buf, colour, limit)
    local open = {}
    for y = 0, H - 1 do for x = 0, W - 1 do
      local k = idx(x, y)
      if not buf[k] and not open[k] then
        local comp, stack, edge = {}, {k}, false
        open[k] = true
        while #stack > 0 do
          local c = table.remove(stack); comp[#comp + 1] = c
          local px, py = c % W, c // W
          if px == 0 or py == 0 or px == W - 1 or py == H - 1 then edge = true end
          for _, o in ipairs({{1,0},{-1,0},{0,1},{0,-1}}) do
            local nx, ny = px + o[1], py + o[2]
            if nx >= 0 and nx < W and ny >= 0 and ny < H then
              local n = idx(nx, ny)
              if not buf[n] and not open[n] then open[n] = true; stack[#stack + 1] = n end
            end
          end
        end
        if not edge and #comp < (limit or 40) then
          for _, c in ipairs(comp) do buf[c] = colour end
        end
      end
    end end
    return buf
  end

  function C.whiskers(buf)
    for pass = 1, 2 do
      local drop = {}
      for k in pairs(buf) do
        if (not buf[k - W] and not buf[k + W]) or (not buf[k - 1] and not buf[k + 1]) then drop[#drop + 1] = k end
      end
      for _, k in ipairs(drop) do buf[k] = nil end
    end
  end

  -- a flat patch of one tone smaller than n px takes the tone it mostly touches
  function C.despeckle(buf, n)
    local seen = {}
    for y = 0, H - 1 do for x = 0, W - 1 do
      local k = idx(x, y)
      local c = buf[k]
      if c and not seen[k] then
        local comp, stack, cnt = {}, {k}, {}
        seen[k] = true
        while #stack > 0 do
          local q = table.remove(stack); comp[#comp + 1] = q
          for _, o in ipairs({1, -1, W, -W}) do
            local m = q + o
            local d = buf[m]
            if d == c then
              if not seen[m] then seen[m] = true; stack[#stack + 1] = m end
            elseif d then cnt[d] = (cnt[d] or 0) + 1 end
          end
        end
        if #comp < n then
          local best, bn = nil, 0
          for _, d in ipairs({"W", "Y", "O", "R", "C", "G", "K", "S"}) do
            if (cnt[d] or 0) > bn then best, bn = d, cnt[d] end
          end
          if best then for _, q in ipairs(comp) do buf[q] = best end end
        end
      end
    end end
  end

  -- fill pinholes, recolour one-pixel specks, trim nubs, drop crumbs under minpx
  function C.cleanup(buf, minpx, keep_corners)
    local fill = {}
    for y = 1, H - 2 do for x = 1, W - 2 do
      local k = idx(x, y)
      if not buf[k] then
        local n, cnt, best, bn = 0, {}, nil, 0
        for _, o in ipairs({{1,0},{-1,0},{0,1},{0,-1}}) do
          local c = buf[idx(x + o[1], y + o[2])]
          if c then n = n + 1; cnt[c] = (cnt[c] or 0) + 1; if cnt[c] > bn then best, bn = c, cnt[c] end end
        end
        if n >= 3 then fill[k] = best end
      end
    end end
    for k, c in pairs(fill) do buf[k] = c end
    for pass = 1, 3 do
      local fix, drop = {}, {}
      for y = 0, H - 1 do for x = 0, W - 1 do
        local k = idx(x, y)
        local c = buf[k]
        if c then
          local same, solid = 0, 0
          local cnt, best, bn = {}, nil, 0
          for _, o in ipairs({{1,0},{-1,0},{0,1},{0,-1}}) do
            local n = buf[idx(x + o[1], y + o[2])]
            if n then
              solid = solid + 1
              if n == c then same = same + 1 end
              cnt[n] = (cnt[n] or 0) + 1
              if cnt[n] > bn then best, bn = n, cnt[n] end
            end
          end
          if solid <= 1 then drop[#drop + 1] = k
          elseif same == 0 and best then fix[k] = best end
        end
      end end
      for k, c in pairs(fix) do buf[k] = c end
      for _, k in ipairs(drop) do buf[k] = nil end
    end
    local seen = {}
    for y = 0, H - 1 do for x = 0, W - 1 do
      local k = idx(x, y)
      if buf[k] and not seen[k] then
        local comp, stack = {}, {k}
        seen[k] = true
        while #stack > 0 do
          local c = table.remove(stack); comp[#comp + 1] = c
          local px, py = c % W, c // W
          for dy = -1, 1 do for dx = -1, 1 do
            local nx, ny = px + dx, py + dy
            if nx >= 0 and nx < W and ny >= 0 and ny < H then
              local n = idx(nx, ny)
              if buf[n] and not seen[n] then seen[n] = true; stack[#stack + 1] = n end
            end
          end end
        end
        if #comp < minpx then
          for _, c in ipairs(comp) do buf[c] = nil end
        elseif #comp < 90 and minpx > 4 and not keep_corners then
          local x0, x1, y0, y1 = W, 0, H, 0
          for _, c in ipairs(comp) do
            x0, x1 = math.min(x0, c % W), math.max(x1, c % W)
            y0, y1 = math.min(y0, c // W), math.max(y1, c // W)
          end
          for _, c in ipairs({idx(x0, y0), idx(x1, y0), idx(x0, y1), idx(x1, y1)}) do buf[c] = nil end
        end
      end
    end end
  end

  -- the last look at a whole drawing (layers bottom to top): no pinholes, specks or lone pixels, even where two
  -- layers meet; fixes go on the top layer, drops come off all of them
  function C.polish(layers)
    local top = layers[#layers]
    local all = {}
    for _, l in ipairs(layers) do for k, c in pairs(l) do all[k] = c end end
    local function put(k, c) all[k] = c; top[k] = c end
    local holed = {}
    for k, c in pairs(all) do holed[k] = c end
    C.fill_holes(holed, "?", 14)
    for pass = 1, 14 do
      local fix = {}
      for k, c in pairs(holed) do
        if c == "?" and not all[k] then
          local n = all[k - 1] or all[k - W] or all[k + 1] or all[k + W]
          if n then fix[k] = n end
        end
      end
      for k, c in pairs(fix) do put(k, c) end
    end
    local seen = {}
    for y = 1, H - 2 do for x = 1, W - 2 do
      local k = idx(x, y)
      local c = all[k]
      if c and not seen[k] then
        local comp, stack, cnt, open = {}, {k}, {}, false
        seen[k] = true
        while #stack > 0 do
          local q = table.remove(stack); comp[#comp + 1] = q
          for _, o in ipairs({1, -1, W, -W}) do
            local m = q + o
            local d = all[m]
            if d == c then
              if not seen[m] then seen[m] = true; stack[#stack + 1] = m end
            elseif d then cnt[d] = (cnt[d] or 0) + 1
            else open = true end
          end
        end
        if #comp < 5 and not open then
          local best, bn = nil, 0
          for _, d in ipairs({"W", "Y", "O", "R", "C", "G", "K", "S"}) do
            if (cnt[d] or 0) > bn then best, bn = d, cnt[d] end
          end
          if best then for _, q in ipairs(comp) do put(q, best) end end
        end
      end
    end end
    local lone = {}
    for k in pairs(all) do
      local any = false
      for _, o in ipairs({1, -1, W, -W, W + 1, W - 1, -W + 1, -W - 1}) do if all[k + o] then any = true end end
      if not any then lone[#lone + 1] = k end
    end
    for _, k in ipairs(lone) do for _, l in ipairs(layers) do l[k] = nil end end
  end

  return C
end

-- ================================================================ timing
-- game time -> the ring's animation step (the break-up is keyed in steps)
local WARP = { {0, 0}, {1.5, 1}, {3.5, 2}, {5.5, 3}, {7, 4}, {8, 5}, {12, 12}, {14.5, 17}, {21.5, 25} }
function M.step(tau) return key(WARP, tau) end

-- ================================================================ the model (px, 10 px = 1 block)
local K = 1.35
-- ring centre-line radius and puff size over game time: most of the size is there by tick 3
local RC = { {0, 10}, {0.5, 18}, {1, 23}, {1.5, 26.5}, {2, 29}, {2.5, 30.6}, {3, 31.8}, {4, 33.4}, {5, 34.4}, {6, 35.2},
             {8, 36.8}, {10, 39}, {12, 41.5}, {14, 43.5}, {16, 45}, {18, 46}, {21.5, 47} }
local RS = { {0, 0.74}, {0.5, 0.9}, {1, 0.98}, {2, 0.96}, {3, 0.96}, {6, 1.0}, {9, 1.03}, {13, 0.98}, {16, 0.94},
             {21.5, 0.88} }
local FIREFAT = { {0, 1.1}, {2, 1.08}, {4, 1.0} }
-- how high the ring's centre rides above the ground, and how much of its depth the side camera sees
local HEIGHT = { {0, 17}, {0.5, 24}, {1, 30}, {1.5, 34}, {2, 37}, {3, 41}, {4, 43.5}, {5, 45.5}, {6, 47}, {8, 50},
                 {10, 55}, {12, 61}, {14, 66}, {16, 70}, {18, 73}, {21.5, 76} }
local FLAT = { {0, 0.55}, {1.5, 0.42}, {3, 0.28}, {5, 0.25}, {7, 0.31}, {8, 0.35}, {12, 0.39}, {21.5, 0.4} }
-- the fireball's dome (side view heights) and its churn, both gone once the ring has formed
local DOME = { {0, 0.4}, {0.5, 0.75}, {1.5, 1.0}, {3.5, 1.0}, {5, 0.75}, {6.5, 0.35}, {8, 0} }
local ROIL = { {0, 0.4}, {1, 1.0}, {4.5, 1.0}, {7.5, 0} }
function M.height(tau) return key(HEIGHT, tau) end
function M.flat(tau) return key(FLAT, tau) end

-- a = angle (deg, 0 = right, 90 = near side), o = radial offset, r = radius, hi = lighter mass, to = the angle it
-- creeps toward while dying, so a piece of the ring shortens as one arc; m = the mass it is shaded with;
-- up = its height in the fireball, drop = its height in the ring (side view)
local PUFFS = {
  { a = 196, m = 1, o =  0.8, r = 6.2, hi = true,  to = 214, death = 20.8, dur = 6,   up =  6, drop =  1, lobes = { {0.55, -0.45, 0.62} }, knobs = { {-0.75, 0.3, 0.46} } },
  { a = 217, m = 1, o =  0.0, r = 9.8, hi = true,  to = 217, death = 24.5, dur = 8.5, up = 17, drop = -1, lobes = { {0.5, 0.55, 0.62}, {-0.4, -0.65, 0.55} }, knobs = { {0.88, -0.3, 0.42}, {-0.82, 0.3, 0.4}, {0.2, -1.0, 0.4} } },
  { a = 240, m = 1, o = -1.6, r = 7.0, hi = true,  to = 222, death = 22.1, dur = 7,   up =  8, drop =  3, lobes = { {0.65, 0.3, 0.55} }, knobs = { {-0.8, 0.45, 0.44} } },
  { a = 261, m = 6, o =  0.4, r = 5.2, hi = false, to = 290, death = 19.0, dur = 4,   up = 22, drop = -3, lobes = { {0.3, 0.75, 0.75} }, knobs = { {0.75, -0.35, 0.6}, {-0.72, 0.45, 0.58} } },
  { a = 279, m = 6, o = -1.8, r = 4.6, hi = false, to = 300, death = 20.2, dur = 5,   up = 13, drop =  1, lobes = { {0.45, 0.6, 0.7} }, knobs = { {-0.7, 0.1, 0.6} } },
  { a = 303, m = 2, o =  0.2, r = 8.4, hi = true,  to = 303, death = 22.1, dur = 7.5, up = 19, drop = -2, lobes = { {0.35, 0.7, 0.6}, {-0.55, -0.35, 0.5} }, knobs = { {0.9, -0.15, 0.4}, {-0.8, 0.4, 0.4} } },
  { a = 327, m = 2, o = -0.8, r = 5.8, hi = true,  to = 312, death = 20.6, dur = 5,   up =  7, drop =  2, lobes = { {0.6, 0.35, 0.58} }, knobs = { {-0.65, -0.55, 0.45}, {0.8, 0.2, 0.45}, {-0.92, 0.3, 0.5} } },
  { a = 349, m = 7, o = -0.4, r = 5.3, hi = false, to = 22,  death = 19.2, dur = 4,   up = 11, drop = -1, lobes = { {-0.3, 0.8, 0.75} }, knobs = { {0.7, -0.2, 0.62}, {-0.8, -0.1, 0.6} } },
  { a =  11, m = 3, o =  1.0, r = 6.8, hi = true,  to = 26,  death = 20.9, dur = 6,   up = -2, drop =  1, lobes = { {0.55, -0.4, 0.55} }, knobs = { {0.85, 0.35, 0.45}, {-0.85, 0.25, 0.46} } },
  { a =  34, m = 3, o =  0.6, r = 9.0, hi = true,  to = 34,  death = 22.0, dur = 7,   up =  4, drop =  3, lobes = { {0.45, 0.6, 0.58}, {-0.6, 0.15, 0.55} }, knobs = { {0.9, -0.25, 0.42}, {-0.8, -0.35, 0.4}, {0.15, 1.0, 0.4} } },
  { a =  58, m = 8, o = -0.2, r = 5.4, hi = false, to = 40,  death = 19.6, dur = 5,   up = -6, drop = -2, lobes = { {0.5, 0.45, 0.65} }, knobs = { {-0.75, -0.2, 0.55} } },
  { a =  74, m = 8, o = -0.8, r = 5.2, hi = false, to = 96,  death = 19.4, dur = 5,   up = -3, drop =  2, lobes = { {-0.35, 0.75, 0.75} }, knobs = { {0.7, -0.15, 0.62} } },
  { a =  95, m = 4, o =  0.2, r = 8.0, hi = true,  to = 95,  death = 22.1, dur = 7,   up =  1, drop =  1, lobes = { {0.45, -0.6, 0.58}, {-0.35, 0.7, 0.58} }, knobs = { {0.9, 0.2, 0.42}, {-0.8, -0.3, 0.42} } },
  { a = 118, m = 4, o = -0.8, r = 6.2, hi = true,  to = 103, death = 20.4, dur = 5,   up = -5, drop = -2, lobes = { {0.6, 0.3, 0.55} }, knobs = { {0.8, 0.55, 0.45} } },
  { a = 139, m = 5, o = -0.2, r = 4.4, hi = false, to = 158, death = 18.8, dur = 4,   up =  2, drop =  3, lobes = { {0.2, 0.8, 0.75} }, knobs = { {-0.7, -0.1, 0.62} } },
  { a = 160, m = 5, o =  1.4, r = 7.0, hi = false, to = 163, death = 20.3, dur = 6,   up = -1, drop = -1, lobes = { {0.5, 0.45, 0.6}, {-0.4, -0.5, 0.55} }, knobs = { {0.85, -0.2, 0.44}, {-0.75, 0.45, 0.42} } },
  { a = 179, m = 5, o = -2.4, r = 4.8, hi = false, to = 170, death = 19.4, dur = 4,   up = 10, drop =  2, lobes = { {0.4, -0.55, 0.65} }, knobs = { {-0.65, 0.35, 0.6} } },
}
M.PUFFS = PUFFS
-- the step at which the smoke between puff i and the next is gone: early between arcs (the cuts), late inside one
local LINKS = { 22.0, 22.6, 17.0, 21.0, 21.4, 22.0, 16.4, 21.2, 22.2, 20.8, 17.6, 21.0, 22.0, 16.8, 20.6, 20.8, 18.0 }

-- the five pieces the ring comes apart into: the puff each one gathers on, and its last visible frame
local PIECE = { 1, 1, 1, 2, 2, 2, 2, 3, 3, 3, 3, 4, 4, 4, 5, 5, 5 }
local PIECES = { { core = 2, last = 37 }, { core = 6, last = 33 }, { core = 10, last = 36 }, { core = 13, last = 35 },
                 { core = 16, last = 33 } }
M.SHRINK_FROM = 29

-- the white-hot middle, pushed outward and used up as the centre opens   {x, z, y, r}
local CORE = { {0, 0, 6, 12}, {-11, -7, 14, 8}, {12, -5, 8, 7.5}, {5, 12, -2, 7.5}, {-12, 8, 2, 6.5} }
-- billows that keep the fireball full until about tick 5, then roll out into the ring one after another, so the
-- hole opens with an uneven edge   {x, z, y, r, leaves at tick, gone at tick}
local PLUG = {
  {  0,   0,  9, 12.8, 4.8, 6.4}, {  9,  -9, 19, 9.6, 5.0, 6.9}, { 15,   4,  3, 9.2, 5.9, 8.0},
  {  4,  15, -6,  9.8, 5.2, 7.4}, {-12,  10, -1, 8.6, 5.3, 7.0}, {-15,  -5, 14, 9.2, 5.6, 7.6},
  { -3, -15, 24,  8.8, 5.0, 7.1},
  -- the crown: billows boiling up on top of the young fireball
  { -9,   3, 22, 10.5, 3.0, 5.6}, { 11,  -2, 20, 9.5, 3.8, 6.2},
}

-- the angle's lower right is the shadow side: only there does the darkest tone show
function M.shadow_side(x, y, cx, cy)
  local a = math.deg(math.atan(y - cy, x - cx))
  return a > -27 and a < 117
end

local function puff_state(i, tau, s, f)
  local P = PUFFS[i]
  local life = clamp((P.death - s) / P.dur, 0, 1)
  -- a piece shrinks as a whole (below), so its puffs don't die one by one underneath it
  if s >= 16 and P.death >= 19.4 then life = math.max(life, math.min(0.55, (P.death - 16) / P.dur)) end
  if life <= 0 then return nil end
  local d = (P.to - P.a + 540) % 360 - 180
  local ang = P.a + d * (1 - life) ^ 1.3
  local th = math.rad(ang)
  local grow = clamp(tau / 3, 0, 1)
  local roil = key(ROIL, tau)
  local R = key(RC, tau) + P.o * K * grow + (1 - life) * 3 + 2.6 * roil * math.sin(f * 2 * math.pi / (7 + i % 3) + i * 2.1)
  local r = P.r * K * key(RS, tau) * key(FIREFAT, tau) * (0.34 + 0.66 * life ^ 0.75)
  if not P.hi then r = r * key({ {0, 1.2}, {6, 1.18}, {9, 1.06}, {14, 1.0} }, tau) end
  local ux, uz = math.cos(th), math.sin(th)
  local x, z = ux * R, uz * R
  local y = P.up * key(DOME, tau) + 3.0 * roil * math.sin(f * 2 * math.pi / (8 + i % 4) + i * 4.3)
            + P.drop * clamp((tau - 5) / 3, 0, 1)
  local discs = {}
  local tear = 1 + 0.9 * (1 - life)
  discs[1] = { x = x, z = z, y = y, r = r }
  local function add(ox, oz, rr, oy) discs[#discs + 1] = { x = x + ox, z = z + oz, y = y + (oy or 0), r = rr } end
  for li, l in ipairs(P.lobes) do
    -- each lobe rolls from the inside of the ring over to the outside and back, harder while it is fire
    local ph = f * 2 * math.pi / (13 + (i + li * 3) % 5) + i * 2.4 + li * 1.7
    local roll = (0.16 + 0.2 * roil) * math.sin(ph) * clamp(tau / 1.5, 0, 1)
    local out, along = l[1] + roll, l[2] * tear
    local lr = r * l[3] * (1 + (0.1 + 0.1 * roil) * math.cos(ph))
    add((ux * out - uz * along) * r, (uz * out + ux * along) * r, lr, roil * 0.35 * r * math.cos(ph + li))
  end
  -- small knuckles on the outline, swelling and sinking in turn
  for ki, l in ipairs(P.knobs) do
    local ph = f * 2 * math.pi / (11 + (i * 2 + ki) % 6) + i * 1.3 + ki * 2.2
    local grown = clamp((tau - 0.5) / 2, 0, 1)
    local out, along = l[1] * (1 + (0.1 + 0.14 * roil) * math.sin(ph)), l[2] * tear
    local lr = r * l[3] * (1 + (0.16 + 0.12 * roil) * math.cos(ph)) * grown * clamp(life * 1.5, 0, 1)
    if lr >= 2.3 then
      add((ux * out - uz * along) * r, (uz * out + ux * along) * r, lr, roil * 0.5 * r * math.sin(ph + ki * 2))
    end
  end
  if life < 0.65 and s >= 14 then
    local reach = math.min(1, (0.65 - life) * 3)
    local wr = math.max(3, r * 0.74)
    local side = (i % 2 == 0) and 1 or -1
    add(-uz * wr * 1.15 * reach * side - ux * wr * 0.35, ux * wr * 1.15 * reach * side - uz * wr * 0.35, wr)
  end
  return { discs = discs, x = x, z = z, y = y, r = r, R = R, a = ang, life = life, hi = P.hi, i = i, m = P.m }
end

-- every shape of one instant, and the puff states (for the pieces)
function M.model(f)
  local tau = f * 0.5
  local s = M.step(tau)
  local list, st = {}, {}
  if s >= 23.8 then return list, st end
  for i = 1, #PUFFS do st[i] = puff_state(i, tau, s, f) end
  -- the smoke bridging neighbours, thinning to nothing where the ring will tear
  for i = 1, #PUFFS do
    local j = i % #PUFFS + 1
    local a, b = st[i], st[j]
    if a and b then
      local link = clamp((LINKS[i] - s) / 3.5, 0, 1)
      local fat = 0.72 + 0.05 * ((i * 7) % 5)
      local r = math.min(a.r, b.r) * fat * link ^ 0.6 + 0.8 * link
      if r >= 2.3 then
        local aa, ab = a.a, b.a
        if ab < aa then ab = ab + 360 end
        local discs = {}
        for _, u in ipairs({0.34, 0.66}) do
          local th = math.rad(lerp(aa, ab, u))
          local R = lerp(a.R, b.R, u) + (((i % 3) - 1) * 1.2) * ((u < 0.5) and 1 or -0.4)
          discs[#discs + 1] = { x = math.cos(th) * R, z = math.sin(th) * R, y = lerp(a.y, b.y, u),
                                r = r * ((u < 0.5) and 1 or 0.9) }
        end
        list[#list + 1] = { discs = discs, hi = false, life = math.min(a.life, b.life), link = true, layer = 0, tmass = a.m,
                            piece = PIECE[i], x = (a.x + b.x) / 2, z = (a.z + b.z) / 2, y = (a.y + b.y) / 2 }
      end
    end
  end
  for i = 1, #PUFFS do
    local p = st[i]
    if p then
      p.layer = p.hi and 2 or 1
      p.piece = PIECE[i]
      list[#list + 1] = p
    end
  end
  local k = key({ {0, 1}, {1, 1.12}, {2, 0.95}, {3, 0.65}, {4, 0} }, tau)
  if k > 0 then
    local spread = key({ {0, 0.5}, {1.5, 1.2}, {3, 1.9}, {4, 2.4} }, tau)
    local discs = {}
    for ci, c in ipairs(CORE) do
      local x, z = c[1] * spread, c[2] * spread
      if ci == 1 then
        local go = key({ {0, 0}, {2, 1}, {3, 9}, {4, 18} }, tau)
        x, z = -go, -go * 0.8
      end
      discs[#discs + 1] = { x = x, z = z, y = c[3] * key(DOME, tau), r = c[4] * k }
    end
    list[#list + 1] = { discs = discs, hi = true, life = 1, core = true, layer = 3, x = 0, z = 0, y = 6 }
  end
  if tau >= 1 and tau < 8 then
    local R = key(RC, tau)
    local q = math.min(1, R / 29)
    for n, b in ipairs(PLUG) do
      local u = clamp((tau - b[5]) / (b[6] - b[5]), 0, 1)
      if u < 1 then
        local x, z = b[1] * q, b[2] * q
        local d = math.sqrt(x * x + z * z)
        local ux, uz = -0.78, -0.62
        if d > 0.5 then ux, uz = x / d, z / d end
        local go = u * u * (3 - 2 * u)
        local nd = lerp(d, R * 0.9, go)
        local ph = f * 2 * math.pi / (8 + n % 3) + n * 1.9
        local r = b[4] * q * (1 - 0.55 * go) * (1 + 0.14 * math.sin(ph)) * clamp((tau - 0.5) / 1.5, 0.4, 1)
        local px, pz = ux * nd + 1.8 * math.cos(ph), uz * nd + 1.8 * math.sin(ph)
        local y = b[3] * key(DOME, tau) * (1 - 0.6 * go) + 2.5 * math.sin(ph * 1.3)
        list[#list + 1] = { discs = { { x = px, z = pz, y = y, r = r },
                                      { x = px - uz * r * 0.75, z = pz + ux * r * 0.75, y = y + r * 0.3 * math.cos(ph), r = r * 0.62 },
                                      { x = px + ux * r * 0.5 + uz * r * 0.45, z = pz + uz * r * 0.5 - ux * r * 0.45, y = y - r * 0.3 * math.cos(ph), r = r * 0.55 } },
                            x = px, z = pz, y = y, r = r, i = n + 1, hi = (n ~= 4 and n ~= 6), life = 1, layer = 0.8,
                            plug = n, dull = not (n == 2 or n == 3 or n == 7 or n == 8) }
      end
    end
  end
  return list, st
end

-- ---------------------------------------------------------------- late on, each piece draws into a short wisp
-- list: screen shapes ({discs = {{x, y, r}}}); frame(core puff state) -> centre x, y, outward and along unit vectors
-- sooner = {[piece] = last frame}: a view that sees a piece end-on lets it go before it rounds into a ball
function M.draw_in(list, st, f, frame, sooner)
  local bites = {}
  if f <= M.SHRINK_FROM then return list, bites end
  local kept = {}
  local pieces = {}
  for i, P in ipairs(PIECES) do pieces[i] = { core = P.core, last = (sooner and sooner[i]) or P.last } end
  for _, sh in ipairs(list) do
    local id = sh.piece or (sh.i and PIECE[sh.i])
    local P = id and pieces[id]
    local c = P and st[P.core]
    if c and f <= P.last then
      local k = 0.5 + 0.5 * (P.last - f) / (P.last - M.SHRINK_FROM)
      local cx, cy, ox, oy, tx, ty = frame(c)
      for di, d in ipairs(sh.discs) do
        local ex, ey = d[1] - cx, d[2] - cy
        local out, along = (ex * ox + ey * oy) * k * 0.7, (ex * tx + ey * ty) * (0.35 + 0.65 * k)
        d[1] = cx + out * ox + along * tx
        d[2] = cy + out * oy + along * ty
        d[3] = d[3] * k
        if sh.i == P.core and not sh.link and di == 1 then d[3] = math.max(4, d[3]) end
      end
      -- the heart of a piece stays drawn out along the ring, so what is left is oblong
      if sh.i == P.core and not sh.link then
        local d = sh.discs[1]
        local r = math.max(3.2, d[3] * 0.68)
        sh.discs[#sh.discs + 1] = {d[1] + tx * r * 1.6, d[2] + ty * r * 1.6, r}
        sh.discs[#sh.discs + 1] = {d[1] - tx * r * 1.4, d[2] - ty * r * 1.4, r * 0.8}
      end
      kept[#kept + 1] = sh
    end
  end
  -- the last two drawings of a piece are eaten from the lower right, leaving a ragged sliver, never a ball
  for _, P in ipairs(pieces) do
    local c = st[P.core]
    local left = P.last - f
    if c and left >= 0 and left < 2 then
      local cx, cy = frame(c)
      local d = (left == 1) and 7.5 or 5
      bites[#bites + 1] = {cx + d, cy + d, (left == 1) and 6.6 or 6.4}
    end
  end
  return kept, bites
end

-- ================================================================ tones {rim, shaded side, body, lit}
-- masses cool a little before or after one another, so the fire dies unevenly
local DELAY = { [1] = -0.25, [2] = 0.25, [3] = -0.5, [4] = 0.0, [5] = 0.5, [6] = 0.25, [7] = 0.5, [8] = 0.0 }
function M.tones(tau, hi, mass, lee, back)
  local pale = tau + ((mass == 1) and -0.5 or 0)
  if pale >= 16.5 then return back and {"G", "G", "G", "C"} or {"G", "G", "C", "C"} end
  if pale >= 15 then return back and {"K", "G", "G", "C"} or {"G", "G", "G", "C"} end
  if back and tau >= 15 then return {"G", "G", "G", "C"} end
  if back and tau >= 14 then return {"K", "K", "G", "G"} end
  local t = tau + (DELAY[mass or 4] or 0)
  if tau < 0.75 then return {"O", "Y", "Y", "W"} end
  if tau < 1.25 then
    if hi then return {"O", "O", "Y", "W"} end
    return {"R", "O", "O", "Y"}
  end
  if t < 6.0 then
    if hi then return {"R", "O", "Y", "W"} end
    return {"R", "O", "O", "Y"}
  end
  if t < 6.75 then
    if hi then return {"R", "O", "Y", "C"} end
    return {"R", "O", "O", "Y"}
  end
  if t < 7.75 and tau < 7.75 then
    if lee and not back then return {"S", "O", "G", "C"} end
    if back then return {"S", "K", "K", "G"} end
    return {"S", "K", "G", "C"}
  end
  local rim = (tau >= 14) and "K" or "S"
  if back then return {rim, "K", "K", "G"} end
  if hi or not lee then return {rim, "K", "G", "C"} end   -- anything facing the light is a tone up
  return {rim, "K", "K", "G"}
end

-- ================================================================ the cel painter
-- per billow: crescent depth, lean (more from the left or from above), lump position in radii
local VARY = { {1.0, 0.7, -0.42, 0.0}, {1.14, 0.95, 0.02, -0.48}, {0.9, 0.55, -0.12, -0.3}, {1.06, 0.82, -0.46, -0.14},
               {0.95, 0.62, -0.05, -0.42} }

-- shapes arrive in screen space, already in paint order. Shapes sharing a mass are shaded as one body: one shaded
-- side, lit patches on its bigger puffs only. Only the outline of the whole gets the darkest tone.
-- view = { cx, cy = the centre of the effect on screen, side = true for the side view }
function M.paint(C, buf, shapes, tau, view)
  local W, H, idx = C.W, C.H, C.idx
  local cx, cy = view.cx, view.cy
  local groups, by = {}, {}
  for _, s in ipairs(shapes) do
    local g = s.m and by[s.m]
    if not g then
      g = { discs = {}, members = {}, hi = s.hi, life = s.life, link = s.link, core = s.core }
      groups[#groups + 1] = g
      if s.m then by[s.m] = g end
    end
    g.members[#g.members + 1] = s
    g.life = math.max(g.life, s.life)
    for _, d in ipairs(s.discs) do g.discs[#g.discs + 1] = d end
  end
  local own = {}
  local fire = tau < 6.5
  local inner = view.hole + 2
  for _, g in ipairs(groups) do
    local lead = g.members[1]
    g.lee = lead.px == nil or M.shadow_side(lead.px, lead.pz, 0, 0)
    g.back = view.side and lead.pz ~= nil and lead.pz < -0.35 * view.radius
    local tm = M.tones(tau, g.hi, lead.m or lead.tmass, g.lee, g.back)
    if lead.dull and fire and tau >= 1.25 then tm = {"R", "O", "O", "Y"} end
    g.tm = tm
    local lit, big = {}, 0
    for _, s in ipairs(g.members) do big = math.max(big, s.discs[1][3]) end
    for _, s in ipairs(g.members) do
      local main = s.discs[1]
      local r = main[3]
      if not s.link and not s.core and r >= 4.5 and (r >= big * 0.72 or not s.m) then
        local facing = ((main[1] - cx) + (main[2] - cy)) / 54
        local hs = clamp(1 - 0.2 * math.max(0, facing), 0.74, 1) * (s.hi and 0.94 or ((s.m == 5) and 0.8 or 1.12)) * (fire and 0.84 or 0.94)
        hs = hs * clamp(0.55 + s.life, 0.86, 1)
        hs = hs * clamp((tau - 0.5) / 1.0, 0, 1)   -- the first flash has one hot heart, no separate glints
        if s.dull then hs = hs * 0.7 end
        if hs > 0.22 then
          -- the lit patch swells in from the billow's upper left, then opens into a thick crescent
          local v = VARY[((s.i or 0) % #VARY) + 1]
          local g1 = math.min(1, hs / 0.8)
          local cr = (r - 0.7) * (0.4 + 0.6 * g1)
          local ox, oy = main[1] - (1 - g1) * r * 0.35, main[2] - (1 - g1) * r * 0.4
          local sh = r * (0.32 + 0.36 * math.min(1, hs)) * v[1]
          local lean = view.side and v[2] * 0.55 or v[2]
          lit[#lit + 1] = { on = {ox, oy, cr}, off = {ox + sh * lean, oy + sh * (1.56 - lean), r * 0.96 * (0.4 + 0.6 * g1)} }
          -- a lump at one end of the crescent, so no two billows catch the light as the same arc
          if r >= 8 and hs > 0.5 then
            lit[#lit + 1] = { on = {main[1] + v[3] * r, main[2] + v[4] * r, math.max(2.6, r * 0.3 * math.min(1, hs))} }
          end
        end
      end
    end
    local function in_lit(x, y)
      for _, c in ipairs(lit) do
        if C.in_disc(c.on, x, y, 0, 0) and not (c.off and C.in_disc(c.off, x, y, 0, 0)) then return true end
      end
      return false
    end
    local ks = math.max(2, big * (fire and 0.44 or 0.48))
    C.each_px(g.discs, function(x, y, k)
      local tone
      if g.core then tone = tm[3]
      elseif g.link then tone = tm[2]
      else
        tone = tm[3]
        if not C.in_any(g.discs, x, y, -ks * (view.side and 0.4 or 0.6), -ks * (view.side and 0.95 or 0.8)) then tone = tm[2]
        elseif in_lit(x, y) then tone = tm[4] end
      end
      local under = own[k]
      -- inside the fireball a billow casts no shade on the one under it: no scratch lines through the fire
      if fire and under and tone == tm[2] and tm[2] ~= tm[3] and (view.side or (x - cx) ^ 2 + (y - cy) ^ 2 < inner * inner) then return end
      if under and not g.hi and not under.hi and not under.link and tone == tm[2] and tm[2] ~= tm[3] then return end
      if not (g.link and buf[k]) then buf[k] = tone; own[k] = g end
    end)
    -- the biggest billow of a big mass sits on top of it: a shaded wedge on its far side
    local m = lead.m
    if (m == 1 or m == 3 or m == 4) and tau >= 7.75 and tau < 13.5 and not g.back then
      for _, s in ipairs(g.members) do
        if s.discs[1][3] >= big then
          local dome = { s.discs[1] }
          local k2 = big * 0.36
          local dx, dy = s.discs[1][1], s.discs[1][2]
          C.each_px(dome, function(x, y, k)
            if buf[k] == tm[3] and not C.in_any(dome, x, y, -k2 * 0.6, -k2 * 0.8)
               and (x - dx) + (y - dy) > big * 0.1 then buf[k] = tm[2] end
          end)
        end
      end
    end
  end
  return own, groups
end

-- the white heart and the orange hollows of the young fireball; each {x, y, r} is in screen offsets from the centre
function M.fire_detail(C, buf, tau, view, heart, hollows)
  local cx, cy = view.hx, view.hy
  if tau >= 1 and tau < 4.5 then
    for _, b in ipairs(hollows) do
      local gr = key({ {1, 0.6}, {2, 1.1}, {3, 1.15}, {4.5, 0.75} }, tau)
      local out = key({ {1, 0.6}, {2, 1.0}, {3, 1.35}, {4.5, 1.7} }, tau)
      local d = { {cx + b[1] * out, cy + b[2] * out, b[3] * gr} }
      local ks = math.max(2, b[3] * gr * 0.38)
      C.each_px(d, function(x, y, k)
        if (buf[k] == "Y" or buf[k] == "W") and not C.in_any(d, x, y, -ks * 0.6, -ks * 0.8) then buf[k] = "O" end
      end)
    end
  end
  local hk = key({ {0, 1.55}, {0.5, 1.9}, {1, 1.55}, {1.5, 1.15}, {2.5, 0.9}, {3.5, 0.55}, {4.5, 0} }, tau)
  if hk > 0 then
    local drift = key({ {0, 0}, {2, 3}, {3.5, 9}, {4.5, 15} }, tau)
    local out = {}
    for _, h in ipairs(heart) do
      out[#out + 1] = {cx + h[1] * (0.6 + 0.4 * hk) - drift, cy + h[2] * (0.6 + 0.4 * hk) - drift * 0.8, h[3] * hk}
    end
    C.each_px(out, function(x, y, k)
      if buf[k] then
        if tau < 1.25 then
          buf[k] = "W"
        else
          buf[k] = (buf[k] == "O" or buf[k] == "R") and "Y" or "W"
        end
      end
    end)
  end
end

-- close pinholes, then keep the darkest tone to the shadow side of the outline
function M.finish(C, buf, own, groups, tau, view)
  local W, H, idx = C.W, C.H, C.idx
  local cx, cy = view.cx, view.cy
  local fire = tau < 6.5
  local filled = {}
  for k, c in pairs(buf) do filled[k] = c end
  C.fill_holes(filled, fire and "O" or "K", fire and 60 or 40)
  for k, c in pairs(filled) do if not buf[k] then buf[k] = c; own[k] = own[k - 1] or own[k + 1] or own[k - W] or own[k + W] end end
  for k in pairs(buf) do if not own[k] then own[k] = groups[#groups] end end

  local outside = {}
  local stack = {0}
  outside[0] = true
  while #stack > 0 do
    local c = table.remove(stack)
    local px, py = c % W, c // W
    for _, o in ipairs({{1,0},{-1,0},{0,1},{0,-1}}) do
      local nx, ny = px + o[1], py + o[2]
      if nx >= 0 and nx < W and ny >= 0 and ny < H then
        local n = idx(nx, ny)
        if not buf[n] and not outside[n] then outside[n] = true; stack[#stack + 1] = n end
      end
    end
  end
  local function near(x, y, reach, hole)
    for dy = -reach, reach do for dx = -reach, reach do
      local nx, ny = x + dx, y + dy
      if dx * dx + dy * dy <= reach * reach + 1 and nx >= 0 and nx < W and ny >= 0 and ny < H then
        local n = idx(nx, ny)
        if not buf[n] and ((outside[n] == nil) == hole) then return true end
      end
    end end
    return false
  end
  local change = {}
  for k, c in pairs(buf) do
    local x, y = k % W, k // W
    local lee = M.shadow_side(x, y, cx, cy)
    local edge = outside[idx(x + 1, y + 1)] or outside[idx(x, y + 1)] or outside[idx(x + 1, y)]
    if fire and not edge then edge = outside[idx(x + 2, y + 2)] end
    if tau < 1.25 then
      if edge and lee then change[k] = "O" end
    elseif fire then
      if edge and lee then change[k] = "R"
      elseif c == "R" and (not lee or near(x, y, 5, true) or not near(x, y, 3, false)) then change[k] = "O" end
    else
      if edge and lee and not near(x, y, 2, true) then change[k] = own[k].tm[1]
      elseif (c == "S" or c == "K") and not lee and near(x, y, 4, false) and not own[k].back then change[k] = "G"
      elseif c == "S" then change[k] = "K" end
    end
  end
  for k, c in pairs(change) do buf[k] = c end

  -- no scratch lines inside a mass: shade thinner than a pinch of three pixels melts into the body around it
  local shade = fire and "O" or "K"
  local function thin(from, to)
    local core, keep, melt = {}, {}, {}
    for k, c in pairs(buf) do
      if c == from and buf[k - 1] == from and buf[k + 1] == from and buf[k - W] == from and buf[k + W] == from then core[#core + 1] = k end
    end
    for _, k in ipairs(core) do
      for _, o in ipairs({0, 1, -1, W, -W, W + 1, W - 1, -W + 1, -W - 1}) do keep[k + o] = true end
    end
    for k, c in pairs(buf) do
      if c == from and not keep[k] then
        local x, y = k % W, k // W
        if not near(x, y, 3, false) and not near(x, y, 2, true) and (buf[k - 2] == to or buf[k + 2] == to or buf[k - 2 * W] == to or buf[k + 2 * W] == to or buf[k - 1] == to or buf[k + 1] == to) then
          melt[#melt + 1] = k
        end
      end
    end
    for _, k in ipairs(melt) do buf[k] = to end
  end
  if tau >= 1.25 and fire then thin("O", "Y") elseif tau >= 6.75 and tau < 15 then thin("K", "G") end
  -- the thinning smoke keeps its slate to its edges: no dark slash across a piece
  if tau >= 13.5 and tau < 15 then
    local slash = {}
    for k, c in pairs(buf) do
      if c == "K" and not own[k].back and not near(k % W, k // W, 5, false) and not near(k % W, k // W, 4, true) then slash[#slash + 1] = k end
    end
    for _, k in ipairs(slash) do buf[k] = "G" end
  end
  -- while the smoke takes over, the last warmth glows only along the underside of the whole
  if tau >= 6.75 and tau < 8 then
    local cold = {}
    for k, c in pairs(buf) do
      if (c == "O" or c == "R") and own[k].tm[1] == "S" then
        local x, y = k % W, k // W
        if not near(x, y, 4, false) then cold[#cold + 1] = k end
      end
    end
    for _, k in ipairs(cold) do buf[k] = "K" end
  end
end

-- pale smoke keeps a lit rim toward the light however small it gets
function M.pale_rim(C, buf, tau)
  if tau < 15 then return end
  local W = C.W
  local lit = {}
  for k in pairs(buf) do
    if not buf[k - W - 1] or not buf[k - W * 2 - 2] then lit[#lit + 1] = k end
  end
  for _, k in ipairs(lit) do buf[k] = "C" end
end

-- ================================================================ the flash's jagged spikes and the flung streaks
-- spike = {angle deg, length px, half angle deg, kink deg, fork}; drawn from centre (cx, cy), behind the fireball.
-- The first three drawings are one jagged burst (white-hot inside yellow inside orange, valleys between the tongues);
-- then the tongues tear off as shards and fly on.
local BURST = {
  -- tip factor, valley radius factor, {tip, valley} scale of the yellow layer and of the white one
  [0] = { tip = 0.86, valley = 0.94, Y = {0.88, 0.93}, W = {0.68, 0.85} },
  [1] = { tip = 1.0,  valley = 1.2, Y = {0.86, 0.91}, W = {0.60, 0.79} },
  [2] = { tip = 1.09, valley = 1.2, Y = {0.82, 0.9}, W = {0.50, 0.7} },
}
local SHARD = { [3] = {0.52, 1.13, 0.92}, [4] = {0.8, 1.16, 0.72} }
function M.spikes(C, buf, f, cx, cy, spikes, valley, white_only, side)
  local b = BURST[f]
  if b then
    local function layer(tip, val, col, off)
      local pts = {}
      for n, sp in ipairs(spikes) do
        local a, len, half, kink = sp[1], sp[2] * b.tip * tip, sp[3], sp[4]
        local v = valley * b.valley * val
        local function at(deg, r) local t = math.rad(deg); pts[#pts + 1] = {cx + math.cos(t) * r + off, cy + math.sin(t) * r + off} end
        local long = math.max(len, v * 1.08)
        at(a - half, v * (0.9 + 0.04 * (n % 4)))
        at(a - half * 0.34 + kink, v + (long - v) * 0.42)
        at(a + kink * 0.4, long)
        at(a + half * 0.26 + kink * 0.6, v + (long - v) * 0.34)
        if sp[5] then
          -- a fork: a second, shorter tongue off the same root
          at(a + half * 0.74 + kink, v + (long - v) * 0.66)
          at(a + half * 0.78, v + (long - v) * 0.16)
        end
        at(a + half, v * (0.86 + 0.05 * (n % 3)))
        -- small ragged teeth fill the gap to the next tongue, so the burst has no smooth rim anywhere
        local nx = spikes[n % #spikes + 1]
        local from, to = a + half, nx[1] - nx[3]
        if to < from - 180 then to = to + 360 end
        local gap = to - from
        local down = side and math.sin(math.rad(from + gap / 2)) > 0.7
        if gap > 4 and not down then
          local teeth = math.max(1, math.floor(gap / 11))
          for t = 1, teeth do
            local u = from + gap * (t - 0.5) / teeth
            at(u - gap * 0.18 / teeth, v * 0.92)
            at(u + ((n + t) % 3 - 1) * 2.5, v * (1.1 + 0.07 * ((n * 3 + t) % 3)))
            at(u + gap * 0.24 / teeth, v * 0.9)
          end
        end
      end
      C.polygon(buf, pts, function() return col end)
    end
    if not white_only then
      layer(1.0, 1.0, "O", 0)
      layer(b.Y[1], b.Y[2], "Y", -1)
    end
    layer(b.W[1], b.W[2], "W", -1.5)
    return
  end
  local phase = SHARD[f]
  if not phase or white_only then return end
  for _, sp in ipairs(spikes) do
    local th = math.rad(sp[1] + sp[4] * 0.4)
    local ux, uy = math.cos(th), math.sin(th)
    local px, py = -uy, ux
    local len = sp[2]
    local w, kink = len * math.sin(math.rad(sp[3])) * 0.42 * phase[3], sp[4] * 0.45
    local s, e = phase[1] * len, phase[2] * len
    local function at(d, o) return {cx + ux * d + px * o, cy + uy * d + py * o} end
    local span = e - s
    if len > 32 then
      local pts = {
        at(s - span * 0.3, -kink * 0.3), at(s + span * 0.16, w * 0.85), at(s + span * 0.52, w * 0.32 + kink),
        at(e, kink * 0.5), at(s + span * 0.4, -w * 0.4 + kink * 0.5), at(s + span * 0.08, -w * 0.62),
      }
      C.polygon(buf, pts, function(x, y)
        local d = ((x - cx) * ux + (y - cy) * uy - s) / span
        return (d < 0.62) and "Y" or "O"
      end)
    end
  end
end

-- streak = {angle deg, reach px, life ticks, thick, start px}; sag = how fast gravity pulls it down (side view)
function M.streaks(C, buf, tau, cx, cy, streaks, sag, ceil)
  for _, s in ipairs(streaks) do
    local life = s[3]
    if tau >= 1.5 and tau < life then
      local th = math.rad(s[1])
      local ux, uy = math.cos(th), math.sin(th)
      local function pos(t)
        local u = clamp((t + 0.5) / (life + 0.5), 0, 1)
        local d = s[5] + (s[2] - s[5]) * (1 - (1 - u) ^ 2.6)
        local g = sag * math.max(0, t) ^ 2
        return clamp(cx + ux * d, 2, C.W - 3), clamp(cy + uy * d + g, ceil or 2, C.H - 5), d
      end
      local hx, hy, hd = pos(tau)
      local tx, ty, td = pos(tau - ((tau < 2) and 0.9 or 0.8))
      local dx, dy = tx - hx, ty - hy
      local l = math.sqrt(dx * dx + dy * dy)
      local maxl = (s[4] >= 2 and 17 or 12) * (1 - 0.5 * tau / life)
      if l > maxl then dx, dy, l = dx / l * maxl, dy / l * maxl, maxl end
      if l >= 2.2 then
        local col = (tau < 1) and "W" or ((tau < 3) and "Y" or "O")
        local tail = (tau < 1) and "Y" or "O"
        C.line(buf, hx + dx, hy + dy, hx + dx * 0.45, hy + dy * 0.45, tail)
        C.line(buf, hx + dx * 0.45, hy + dy * 0.45, hx, hy, col)
        if s[4] >= 2 and tau < life * 0.72 then
          local ox, oy = 0, 0
          if math.abs(dx) > math.abs(dy) then oy = 1 else ox = 1 end
          C.line(buf, hx + dx * 0.55 + ox, hy + dy * 0.55 + oy, hx + ox, hy + oy, col)
        end
      end
    end
  end
end

-- burning chunks lobbed out of the fireball: a lumpy head and a tapering tail along their arc
-- {angle deg, reach px, gone at tick, head radius, sag}
function M.chunks(C, buf, tau, cx, cy, chunks, ceil)
  for n, s in ipairs(chunks) do
    local life = s[3]
    if tau >= 1.5 and tau < life then
      local th = math.rad(s[1])
      local ux, uy = math.cos(th), math.sin(th)
      local function pos(t)
        local u = clamp(t / life, 0, 1)
        local d = 16 + (s[2] - 16) * (1 - (1 - u) ^ 2.2)
        local g = s[5] * t ^ 2
        return clamp(cx + ux * d, 6, C.W - 7), clamp(cy + uy * d + g, ceil or 6, C.H - 8)
      end
      local hx, hy = pos(tau)
      local fade = 1 - clamp((tau - life * 0.45) / (life * 0.55), 0, 1)
      local r = s[4] * (0.35 + 0.65 * fade)
      local hot = tau < life * 0.62
      -- the tail runs back along the path it came, thinning; a chunk burns down to a bare streak before it goes
      local px, py = hx, hy
      for i = 1, 4 do
        local qx, qy = pos(tau - 0.42 * i)
        local w0, w = r * (1 - (i - 1) / 4.4), r * (1 - i / 4.4)
        local dx, dy = qx - px, qy - py
        local l = math.sqrt(dx * dx + dy * dy)
        if l > 0.5 then
          local nx, ny = -dy / l, dx / l
          local col = (i <= 1 and hot) and "Y" or "O"
          C.polygon(buf, { {px + nx * w0, py + ny * w0}, {qx + nx * w, qy + ny * w}, {qx - nx * w, qy - ny * w},
                           {px - nx * w0, py - ny * w0} }, function() return col end)
          if i <= 3 then C.line(buf, px, py, qx, qy, col) end
          if i == 1 and fade > 0.3 then
            -- a head drawn out ahead along the flight, pointed, not a ball
            local ux2, uy2 = -dx / l, -dy / l
            local knob = (n % 2 == 0) and 1 or -1
            C.polygon(buf, { {hx + ux2 * r * 2.1, hy + uy2 * r * 2.1}, {hx + nx * r * (1.0 + 0.3 * knob), hy + ny * r * (1.0 + 0.3 * knob)},
                             {px - ux2 * r, py - uy2 * r}, {hx - nx * r * (1.0 - 0.3 * knob), hy - ny * r * (1.0 - 0.3 * knob)} },
                      function(x, y) return (hot and (x - hx) + (y - hy) < 0) and "Y" or "O" end)
          end
        end
        px, py = qx, qy
      end
    end
  end
end

-- ================================================================ sprite output
function M.save(path, W, H, layer_names, frames, tag)
  local spr = Sprite(W, H, ColorMode.RGB)
  local layers = { spr.layers[1] }
  layers[1].name = layer_names[1]
  for i = 2, #layer_names do layers[i] = spr:newLayer(); layers[i].name = layer_names[i] end
  for i = 2, #frames do spr:newEmptyFrame() end
  for fi, bufs in ipairs(frames) do
    spr.frames[fi].duration = 0.025
    for li = 1, #layer_names do
      local buf = bufs[li]
      if buf and next(buf) then
        local img = Image(W, H, ColorMode.RGB)
        for k, c in pairs(buf) do
          local p = M.PAL[c]
          img:putPixel(k % W, k // W, app.pixelColor.rgba(p[1], p[2], p[3], 255))
        end
        spr:newCel(layers[li], spr.frames[fi], img, Point(0, 0))
      end
    end
  end
  spr:newTag(1, #frames).name = tag
  spr:saveAs(path)
  print("frames " .. #frames)
end

return M
