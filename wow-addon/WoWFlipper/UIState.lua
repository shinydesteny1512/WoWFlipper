WoWFlipperUIState = {}

local UIState = WoWFlipperUIState

function UIState.SavePosition(state, centerX, centerY, parentWidth, parentHeight)
  if type(state) ~= "table" or type(centerX) ~= "number" or type(centerY) ~= "number"
      or type(parentWidth) ~= "number" or type(parentHeight) ~= "number"
      or parentWidth <= 0 or parentHeight <= 0 then
    return false
  end

  state.position = { x = centerX / parentWidth, y = centerY / parentHeight }
  return true
end

local function ClampCenter(value, frameSize, parentSize)
  local minimum = math.min(0.5, frameSize / (2 * parentSize))
  local maximum = math.max(0.5, 1 - minimum)
  return math.max(minimum, math.min(maximum, value))
end

function UIState.Position(state, parentWidth, parentHeight, frameWidth, frameHeight)
  local position = type(state) == "table" and state.position or nil
  if type(position) ~= "table" or type(position.x) ~= "number" or type(position.y) ~= "number"
      or position.x < 0 or position.x > 1 or position.y < 0 or position.y > 1
      or type(parentWidth) ~= "number" or type(parentHeight) ~= "number"
      or type(frameWidth) ~= "number" or type(frameHeight) ~= "number"
      or parentWidth <= 0 or parentHeight <= 0 then
    return nil, nil
  end

  local x = ClampCenter(position.x, frameWidth, parentWidth) * parentWidth
  local y = ClampCenter(position.y, frameHeight, parentHeight) * parentHeight
  return x, y
end

return UIState
