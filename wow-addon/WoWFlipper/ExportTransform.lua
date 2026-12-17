WoWFlipperExportTransform = {}

local Transform = WoWFlipperExportTransform

local function ItemIDFromLink(itemLink)
  if type(itemLink) ~= "string" then return nil end
  return tonumber(itemLink:match("item:(%d+)"))
end

function Transform.MakeItem(itemID, itemLink, buyoutPriceCopper, bidPriceCopper, quantity, totalBuyoutPriceCopper)
  itemID = tonumber(itemID)
  quantity = tonumber(quantity) or 0
  if not itemID or itemID <= 0 or quantity <= 0 then return nil end

  buyoutPriceCopper = tonumber(buyoutPriceCopper)
  bidPriceCopper = tonumber(bidPriceCopper)
  if not buyoutPriceCopper or buyoutPriceCopper <= 0 then buyoutPriceCopper = nil end
  if not bidPriceCopper or bidPriceCopper <= 0 then bidPriceCopper = nil end
  if not buyoutPriceCopper and not bidPriceCopper then return nil end

  local unitPriceCopper = math.min(buyoutPriceCopper or math.huge, bidPriceCopper or math.huge)
  local buyoutPriceLevel
  if buyoutPriceCopper then
    totalBuyoutPriceCopper = tonumber(totalBuyoutPriceCopper) or (buyoutPriceCopper * quantity)
    if totalBuyoutPriceCopper > 0 then
      buyoutPriceLevel = {
        unitBuyoutPriceCopper = buyoutPriceCopper,
        totalBuyoutPriceCopper = totalBuyoutPriceCopper,
        quantity = quantity,
      }
    end
  end
  return {
    itemID = itemID,
    itemLink = itemLink,
    unitPriceCopper = unitPriceCopper,
    buyoutPriceCopper = buyoutPriceCopper,
    bidPriceCopper = bidPriceCopper,
    availableQuantity = quantity,
    buyoutPriceLevel = buyoutPriceLevel,
  }
end

local function AddBuyoutPriceLevel(existing, item)
  local level = item.buyoutPriceLevel
  if not level then return end

  existing.buyoutPriceLevels = existing.buyoutPriceLevels or {}
  local key = tostring(level.unitBuyoutPriceCopper)
  local existingLevel = existing.buyoutPriceLevels[key]
  if not existingLevel then
    existing.buyoutPriceLevels[key] = {
      unitBuyoutPriceCopper = level.unitBuyoutPriceCopper,
      totalBuyoutPriceCopper = level.totalBuyoutPriceCopper,
      quantity = level.quantity,
    }
    return
  end

  existingLevel.totalBuyoutPriceCopper = existingLevel.totalBuyoutPriceCopper + level.totalBuyoutPriceCopper
  existingLevel.quantity = existingLevel.quantity + level.quantity
end

function Transform.FromAuctionatorEntry(entry)
  if type(entry) ~= "table" then return nil end
  local itemLink = entry.itemLink
  local info = type(entry.replicateInfo) == "table" and entry.replicateInfo or nil
  if not info then return nil end

  local itemID = tonumber(info[17]) or ItemIDFromLink(itemLink)
  local quantity = tonumber(info[3]) or 0
  local buyout = tonumber(info[10]) or 0
  local bidAmount = tonumber(info[11]) or 0
  local minBid = tonumber(info[8]) or 0
  local minIncrement = tonumber(info[9]) or 0
  local buyoutPrice
  local totalBuyoutPrice
  local bidPrice

  if quantity > 0 and buyout > 0 then
    buyoutPrice = math.ceil(buyout / quantity)
    totalBuyoutPrice = buyout
  end
  local nextBidTotal = bidAmount > 0 and (bidAmount + minIncrement) or minBid
  if quantity > 0 and nextBidTotal > 0 and (buyout <= 0 or nextBidTotal < buyout) then
    bidPrice = math.ceil(nextBidTotal / quantity)
  end

  return Transform.MakeItem(itemID, itemLink, buyoutPrice, bidPrice, quantity, totalBuyoutPrice)
end

function Transform.AddPrice(items, itemKey, item)
  if type(itemKey) ~= "string" or itemKey == "" or type(item) ~= "table" then return end
  local existing = items[itemKey]
  if not existing then
    items[itemKey] = item
    AddBuyoutPriceLevel(item, item)
    return
  end

  AddBuyoutPriceLevel(existing, item)

  local previousUnitPrice = existing.unitPriceCopper
  existing.availableQuantity = existing.availableQuantity + item.availableQuantity
  if item.buyoutPriceCopper and (not existing.buyoutPriceCopper
      or item.buyoutPriceCopper < existing.buyoutPriceCopper) then
    existing.buyoutPriceCopper = item.buyoutPriceCopper
  end
  if item.bidPriceCopper and (not existing.bidPriceCopper or item.bidPriceCopper < existing.bidPriceCopper) then
    existing.bidPriceCopper = item.bidPriceCopper
  end
  existing.unitPriceCopper = math.min(existing.buyoutPriceCopper or math.huge,
      existing.bidPriceCopper or math.huge)
  if item.unitPriceCopper < previousUnitPrice then
    existing.itemLink = item.itemLink
    existing.itemID = item.itemID
  end
end

function Transform.ShouldPreserveListingPriceExport(existingExport, requestedSource)
  if requestedSource ~= "saved_database" or type(existingExport) ~= "table"
      or type(existingExport.items) ~= "table" then
    return false
  end

  for _, item in pairs(existingExport.items) do
    if type(item) == "table" and type(item.buyoutPriceLevels) == "table"
        and next(item.buyoutPriceLevels) ~= nil then
      return true
    end
  end
  return false
end

function Transform.ItemIDFromDatabaseKey(dbKey)
  if type(dbKey) ~= "string" then return nil end
  local itemID = dbKey:match("^gr:(%d+)") or dbKey:match("^g:(%d+)")
      or dbKey:match("^p:(%d+)") or dbKey:match("^(%d+)")
  return tonumber(itemID)
end

function Transform.PrepareSavedScanRecords(records)
  local candidates = {}
  local historyPointsByItemKey = {}
  for _, record in ipairs(records or {}) do
    if type(record) == "table" and type(record.latest) == "table" and type(record.itemData) == "table" then
      local itemID = Transform.ItemIDFromDatabaseKey(record.itemKey)
      local quantity = tonumber(record.latest.available) or 0
      local price = tonumber(record.itemData.m)
      if itemID and itemID > 0 and quantity > 0 and price and price > 0 then
        table.insert(candidates, {
          itemKey = record.itemKey,
          itemID = itemID,
          unitPriceCopper = price,
          buyoutPriceCopper = price,
          availableQuantity = quantity,
        })
        historyPointsByItemKey[record.itemKey] = record.history
      end
    end
  end
  return candidates, historyPointsByItemKey
end

function Transform.HistoryFor(scanDay, points, formatDay)
  local history = {}
  if type(points) ~= "table" or type(formatDay) ~= "function" then return history end

  for _, point in ipairs(points) do
    local rawDay = type(point) == "table" and tonumber(point.rawDay) or nil
    if rawDay and rawDay < scanDay and rawDay >= scanDay - 7 then
      table.insert(history, {
        day = formatDay(rawDay),
        minPriceCopper = point.minSeen,
        maxPriceCopper = point.maxSeen,
        availableQuantity = point.available or 0,
      })
    end
  end
  return history
end
