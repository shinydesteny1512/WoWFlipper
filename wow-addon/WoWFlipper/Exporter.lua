WOWFLIPPER_EXPORT = WOWFLIPPER_EXPORT or nil
WOWFLIPPER_STATE = WOWFLIPPER_STATE or { sequence = 0 }

local DAY_SECONDS = 86400
local MAX_HISTORY_DAYS = 7
local EXPORT_BATCH_SIZE = 200
local statusFrame
local exportButton
local exportInProgress = false
local ExportExistingScan
local professionCaptureGeneration = 0

local function CopyStoredProfessions(target)
  target.professions = {}
  for _, profession in pairs(WOWFLIPPER_STATE.professions or {}) do
    table.insert(target.professions, {
      professionID = profession.professionID,
      name = profession.name,
      recipes = profession.recipes,
    })
  end
end

local function NextSnapshotId(realm, build)
  WOWFLIPPER_STATE.sequence = (tonumber(WOWFLIPPER_STATE.sequence) or 0) + 1
  return table.concat({
    realm, tostring(build or "unknown"), tostring(time()), tostring(WOWFLIPPER_STATE.sequence),
  }, ":")
end

local function RefreshExportProfessionData(professionName, recipeCount)
  local export = WOWFLIPPER_EXPORT
  if type(export) ~= "table" or type(export.items) ~= "table" then return end

  CopyStoredProfessions(export)
  export.snapshotId = NextSnapshotId(export.realm, export.gameBuild)
  print("WoWFlipper: captured " .. professionName .. " (" .. tostring(recipeCount)
      .. " recipes). Reload WoW, then sync the snapshot.")
end

local function ProfessionSignature(profession, recipes)
  local parts = { tostring(profession.professionID), profession.professionName }
  for _, recipe in ipairs(recipes) do
    table.insert(parts, table.concat({ recipe.recipeID, recipe.name, tostring(recipe.outputItemID),
      tostring(recipe.outputQuantity), tostring(recipe.supported) }, "\31"))
    for _, reagent in ipairs(recipe.reagents) do
      table.insert(parts, tostring(reagent.itemID) .. "\31" .. tostring(reagent.quantity))
    end
    table.insert(parts, "\30")
  end
  return table.concat(parts, "\29")
end

local function CaptureCurrentProfession()
  if not C_TradeSkillUI or type(C_TradeSkillUI.GetBaseProfessionInfo) ~= "function"
      or type(C_TradeSkillUI.GetAllRecipeIDs) ~= "function"
      or type(C_TradeSkillUI.GetRecipeInfo) ~= "function"
      or type(C_TradeSkillUI.GetRecipeSchematic) ~= "function" then return end

  local ok, failure = pcall(function()
    local profession = C_TradeSkillUI.GetBaseProfessionInfo()
    if type(profession) ~= "table" or not profession.professionID or not profession.professionName then return end
    local recipes = {}
    for _, recipeID in ipairs(C_TradeSkillUI.GetAllRecipeIDs() or {}) do
      local info = C_TradeSkillUI.GetRecipeInfo(recipeID)
      local schematic = C_TradeSkillUI.GetRecipeSchematic(recipeID, false)
      if info and schematic and schematic.outputItemID and (schematic.quantityMin or 0) > 0 then
        local reagents = {}
        local supported = schematic.recipeType == nil or schematic.recipeType == 1
        for _, slot in ipairs(schematic.reagentSlotSchematics or {}) do
          local options = slot.reagents or {}
          if slot.required == false or #options ~= 1 or not options[1].itemID
              or (slot.quantityRequired or 0) <= 0 then
            supported = false
          else
            table.insert(reagents, { itemID = options[1].itemID, quantity = slot.quantityRequired })
          end
        end
        if #reagents == 0 then supported = false end
        table.insert(recipes, {
          recipeID = tostring(recipeID), name = info.name or schematic.name or ("Recipe " .. tostring(recipeID)),
          outputItemID = schematic.outputItemID, outputQuantity = schematic.quantityMin,
          supported = supported, reagents = reagents,
        })
      end
    end
    WOWFLIPPER_STATE.professions = WOWFLIPPER_STATE.professions or {}
    local signature = ProfessionSignature(profession, recipes)
    local professionKey = tostring(profession.professionID)
    local previous = WOWFLIPPER_STATE.professions[professionKey]
    if previous and previous.captureSignature == signature then return end
    WOWFLIPPER_STATE.professions[professionKey] = {
      professionID = profession.professionID, name = profession.professionName, recipes = recipes,
      captureSignature = signature,
    }
    RefreshExportProfessionData(profession.professionName, #recipes)
  end)
  if not ok then print("WoWFlipper: profession recipe capture failed: " .. tostring(failure)) end
end

local function SetStatus(title, detail, progress)
  if not statusFrame then return end
  statusFrame.status:SetText(title)
  statusFrame.detail:SetText(detail or "")
  statusFrame.progress:SetValue(math.max(0, math.min(100, progress or 0)))
end

local function FailExport(ticker, errorMessage)
  if ticker then ticker:Cancel() end
  exportInProgress = false
  if exportButton then exportButton:SetEnabled(true) end
  local message = tostring(errorMessage):gsub("[%c]", " ")
  SetStatus("Export failed", message:sub(1, 180), 0)
  print("WoWFlipper: export failed: " .. message)
end

local function CreateStatusFrame()
  if statusFrame then return statusFrame end

  local panel = CreateFrame("Frame", "WoWFlipperStatusFrame", UIParent, "BackdropTemplate")
  panel:SetSize(300, 164)
  panel:SetPoint("CENTER", UIParent, "CENTER", 0, -180)
  panel:SetFrameStrata("DIALOG")
  panel:SetBackdrop({
    bgFile = "Interface/Tooltips/UI-Tooltip-Background",
    edgeFile = "Interface/Tooltips/UI-Tooltip-Border",
    tile = true,
    tileSize = 16,
    edgeSize = 12,
    insets = { left = 3, right = 3, top = 3, bottom = 3 },
  })
  panel:SetBackdropColor(0.035, 0.045, 0.06, 0.96)
  panel:SetMovable(true)
  panel:EnableMouse(true)
  panel:RegisterForDrag("LeftButton")
  panel:SetScript("OnDragStart", panel.StartMoving)
  panel:SetScript("OnDragStop", panel.StopMovingOrSizing)

  panel.title = panel:CreateFontString(nil, "OVERLAY", "GameFontNormalLarge")
  panel.title:SetPoint("TOPLEFT", panel, "TOPLEFT", 14, -12)
  panel.title:SetText("WoWFlipper")

  local close = CreateFrame("Button", nil, panel, "UIPanelCloseButton")
  close:SetPoint("TOPRIGHT", panel, "TOPRIGHT", -3, -3)
  close:SetScript("OnClick", function() panel:Hide() end)

  panel.status = panel:CreateFontString(nil, "OVERLAY", "GameFontHighlight")
  panel.status:SetPoint("TOPLEFT", panel.title, "BOTTOMLEFT", 0, -12)
  panel.status:SetWidth(270)
  panel.status:SetJustifyH("LEFT")

  panel.detail = panel:CreateFontString(nil, "OVERLAY", "GameFontHighlightSmall")
  panel.detail:SetPoint("TOPLEFT", panel.status, "BOTTOMLEFT", 0, -5)
  panel.detail:SetWidth(270)
  panel.detail:SetJustifyH("LEFT")

  exportButton = CreateFrame("Button", nil, panel, "UIPanelButtonTemplate")
  exportButton:SetPoint("BOTTOMLEFT", panel, "BOTTOMLEFT", 14, 38)
  exportButton:SetSize(272, 22)
  exportButton:SetText("Export saved scan")
  exportButton:SetScript("OnClick", function()
    if ExportExistingScan then ExportExistingScan() end
  end)

  panel.progress = CreateFrame("StatusBar", nil, panel)
  panel.progress:SetPoint("BOTTOMLEFT", panel, "BOTTOMLEFT", 14, 14)
  panel.progress:SetSize(272, 14)
  panel.progress:SetStatusBarTexture("Interface/TargetingFrame/UI-StatusBar")
  panel.progress:SetStatusBarColor(0.18, 0.68, 0.42, 1)
  panel.progress:SetMinMaxValues(0, 100)
  panel.progress:SetValue(0)
  local barBackground = panel.progress:CreateTexture(nil, "BACKGROUND")
  barBackground:SetAllPoints()
  barBackground:SetColorTexture(0.12, 0.14, 0.17, 1)

  statusFrame = panel
  SetStatus("Waiting for Auctionator scan", "Start a full scan at the auction house.", 0)
  panel:Show()
  return panel
end

SLASH_WOWFLIPPER1 = "/wowflipper"
SLASH_WOWFLIPPER2 = "/wflipper"
SlashCmdList.WOWFLIPPER = function(message)
  local panel = CreateStatusFrame()
  local command = (message or ""):lower():match("^%s*(.-)%s*$")
  if command == "export" then
    panel:Show()
    if ExportExistingScan then ExportExistingScan() end
  elseif command == "show" then
    panel:Show()
  elseif command == "hide" then
    panel:Hide()
  elseif panel:IsShown() then
    panel:Hide()
  else
    panel:Show()
  end
end

local function ItemIDFromLink(itemLink)
  if type(itemLink) ~= "string" then return nil end
  return tonumber(itemLink:match("item:(%d+)"))
end

local function ItemInfoFunction()
  if C_Item and type(C_Item.GetItemInfo) == "function" then
    return C_Item.GetItemInfo
  end
  -- TODO: Re-check the legacy API fallback when older client builds stop being supported.
  return type(GetItemInfo) == "function" and GetItemInfo or nil
end

local function ItemInstantInfoFunction()
  if C_Item and type(C_Item.GetItemInfoInstant) == "function" then
    return C_Item.GetItemInfoInstant
  end
  -- TODO: Re-check the legacy API fallback when older client builds stop being supported.
  return type(GetItemInfoInstant) == "function" and GetItemInfoInstant or nil
end

local function ItemClassName(classID)
  if C_Item and type(C_Item.GetItemClassInfo) == "function" then
    return C_Item.GetItemClassInfo(classID)
  end
  -- TODO: Re-check the legacy API fallback when older client builds stop being supported.
  if type(GetItemClassInfo) == "function" then
    return GetItemClassInfo(classID)
  end
end

local function ItemSubclassName(classID, subclassID)
  if C_Item and type(C_Item.GetItemSubClassInfo) == "function" then
    return C_Item.GetItemSubClassInfo(classID, subclassID)
  end
  -- TODO: Re-check the legacy API fallback when older client builds stop being supported.
  if type(GetItemSubClassInfo) == "function" then
    return GetItemSubClassInfo(classID, subclassID)
  end
end

local function ContinueWhenItemLoaded(itemID, callback)
  if type(Item) ~= "table" or type(Item.CreateFromItemID) ~= "function" then
    callback()
    return
  end

  local ok, itemObject = pcall(function() return Item:CreateFromItemID(itemID) end)
  if not ok or not itemObject or type(itemObject.ContinueOnItemLoad) ~= "function" then
    callback()
    return
  end

  local completed = false
  local function complete()
    if completed then return end
    completed = true
    callback()
  end

  local registered = pcall(function() itemObject:ContinueOnItemLoad(complete) end)
  if not registered then complete() end
end

local function ItemNameWithSuffix(name, itemID, itemKey)
  if type(name) ~= "string" or type(itemKey) ~= "string" then return name end
  local keyItemID, suffixIndex = itemKey:match("^gr:(%d+):(%d+)$")
  local suffixes = Auctionator and Auctionator.Utilities and Auctionator.Utilities.SuffixLabels
  local suffix = suffixes and tonumber(suffixIndex) and suffixes[tonumber(suffixIndex)]
  if tonumber(keyItemID) ~= tonumber(itemID) or type(suffix) ~= "string" or suffix == "" then
    return name
  end
  if name:sub(-#suffix) == suffix then return name end
  return name .. " " .. suffix
end

local function ItemNames(itemID, itemLink, itemKey)
  local item = itemLink or itemID
  local itemInfo = ItemInfoFunction()
  local name, quality, iconFileId
  if type(itemInfo) == "function" and item then
    local itemName, _, itemQuality, _, _, _, _, _, _, itemIconFileId = itemInfo(item)
    name = itemName
    quality = itemQuality
    iconFileId = itemIconFileId
  end

  local classID, subclassID
  local itemInstantInfo = ItemInstantInfoFunction()
  if itemInstantInfo and item then
    local _, _, _, _, _, foundClassID, foundSubclassID = itemInstantInfo(item)
    classID = foundClassID
    subclassID = foundSubclassID
  end
  classID = classID or 0
  subclassID = subclassID or 0

  local nameByID = C_Item and C_Item.GetItemNameByID
  if not name and type(nameByID) == "function" then
    name = nameByID(item or itemID)
  end
  if not iconFileId and C_Item and type(C_Item.GetItemIconByID) == "function" then
    iconFileId = C_Item.GetItemIconByID(item or itemID)
  end
  if type(iconFileId) ~= "number" or iconFileId <= 0 then
    iconFileId = nil
  end
  local className = ItemClassName(classID)
  local subclassName = ItemSubclassName(classID, subclassID)
  name = ItemNameWithSuffix(name or ("Item " .. tostring(itemID)), itemID, itemKey)
  return name, quality,
    classID, className or ("Class " .. tostring(classID)),
    subclassID, subclassName or ("Type " .. tostring(subclassID)), iconFileId
end

local function ToDate(dayNumber)
  local timestamp = dayNumber * DAY_SECONDS + Auctionator.Constants.SCAN_DAY_0
  return date("!%Y-%m-%d", timestamp)
end

local function HistoryFor(itemKey, scanDay, points)
  local history = {}
  if points == nil then
    if not Auctionator.Database or type(Auctionator.Database.GetPriceHistory) ~= "function" then
      return history
    end
    points = Auctionator.Database:GetPriceHistory(itemKey)
  end
  if type(points) ~= "table" then return history end

  for _, point in ipairs(points) do
    local rawDay = type(point) == "table" and tonumber(point.rawDay) or nil
    if rawDay and rawDay < scanDay and rawDay >= scanDay - MAX_HISTORY_DAYS then
      table.insert(history, {
        day = ToDate(rawDay),
        minPriceCopper = point.minSeen,
        maxPriceCopper = point.maxSeen,
        availableQuantity = point.available or 0,
      })
    end
  end
  return history
end

local function CurrentRealmName()
  local realm
  if type(GetRealmName) == "function" then
    realm = GetRealmName()
  end
  if type(realm) ~= "string" or realm:match("^%s*$") then
    if type(GetNormalizedRealmName) == "function" then
      realm = GetNormalizedRealmName()
    end
  end
  if type(realm) ~= "string" or realm:match("^%s*$") then
    return "Unknown Realm"
  end
  return realm
end

local function BuildExport(items, scanType, exportDay, completedAt, historyPointsByItemKey)
  local entries = {}
  for itemKey, item in pairs(items) do
    if item.unitPriceCopper and item.unitPriceCopper > 0 then
      table.insert(entries, { itemKey = itemKey, item = item })
    end
  end

  local outputItems = {}
  local scanTimestamp = completedAt or time()
  local scanDay = exportDay or math.floor((scanTimestamp - Auctionator.Constants.SCAN_DAY_0) / DAY_SECONDS)
  local index = 1

  SetStatus("Preparing export", "Preparing " .. tostring(#entries) .. " items with prices and history …", 80)

  local function CompleteExport()
    table.sort(outputItems, function(left, right) return left.itemKey < right.itemKey end)
    local realm = CurrentRealmName()
    local build = type(GetBuildInfo) == "function" and select(4, GetBuildInfo()) or "unknown"
    local snapshotId = NextSnapshotId(realm, build)

    WOWFLIPPER_EXPORT = {
      schemaVersion = 1,
      snapshotId = snapshotId,
      realm = realm,
      gameBuild = tostring(build or "unknown"),
      scanCompletedAt = scanTimestamp,
      scanType = "full",
      scanSource = scanType,
      items = outputItems,
    }
    CopyStoredProfessions(WOWFLIPPER_EXPORT)
    exportInProgress = false
    if exportButton then exportButton:SetEnabled(true) end
    SetStatus("Export complete", tostring(#outputItems) .. " items saved. Type /reload to save the export.", 100)
    if Auctionator.Utilities and type(Auctionator.Utilities.Message) == "function" then
      Auctionator.Utilities.Message(
        "WoWFlipper: saved " .. tostring(#outputItems) .. " items. Reload or exit WoW to sync.")
    end
  end

  local function ProcessBatch()
    local last = math.min(index + EXPORT_BATCH_SIZE - 1, #entries)
    local pending = last - index + 1
    local batchFinished = false

    local function finishBatch()
      if batchFinished then return end
      batchFinished = true

      local ok, failure = pcall(function()
        for i = index, last do
          local entry = entries[i]
          local itemKey = entry.itemKey
          local item = entry.item
          local name, quality, classID, className, subclassID, subclassName, iconFileId =
            ItemNames(item.itemID, item.itemLink, itemKey)
          table.insert(outputItems, {
            itemKey = itemKey,
            itemID = item.itemID,
            name = name,
            classID = classID,
            className = className,
            subclassID = subclassID,
            subclassName = subclassName,
            iconFileId = iconFileId,
            quality = quality,
            unitPriceCopper = item.unitPriceCopper,
            buyoutPriceCopper = item.buyoutPriceCopper,
            bidPriceCopper = item.bidPriceCopper,
            availableQuantity = item.availableQuantity,
            history = HistoryFor(itemKey, scanDay,
                historyPointsByItemKey and historyPointsByItemKey[itemKey]),
          })
        end

        index = last + 1
        local processed = math.min(index - 1, #entries)
        local progress = #entries > 0 and (80 + (processed / #entries) * 19) or 99
        SetStatus("Loading item data",
          "Items with names: " .. tostring(processed) .. " / " .. tostring(#entries), progress)

        if index > #entries then
          CompleteExport()
        else
          C_Timer.After(0.01, ProcessBatch)
        end
      end)
      if not ok then FailExport(nil, failure) end
    end

    local function itemLoaded()
      if batchFinished then return end
      pending = pending - 1
      if pending == 0 then finishBatch() end
    end

    if pending <= 0 then
      CompleteExport()
      return
    end

    C_Timer.After(5, finishBatch)
    for i = index, last do
      ContinueWhenItemLoaded(entries[i].item.itemID, itemLoaded)
    end
  end

  ProcessBatch()
end

local function MakeItem(itemID, itemLink, buyoutPriceCopper, bidPriceCopper, quantity)
  if not itemID or quantity <= 0 then
    return nil
  end
  if not buyoutPriceCopper or buyoutPriceCopper <= 0 then buyoutPriceCopper = nil end
  if not bidPriceCopper or bidPriceCopper <= 0 then bidPriceCopper = nil end
  if not buyoutPriceCopper and not bidPriceCopper then return nil end
  local unitPriceCopper = math.min(buyoutPriceCopper or math.huge, bidPriceCopper or math.huge)
  return { itemID = itemID, itemLink = itemLink, unitPriceCopper = unitPriceCopper,
    buyoutPriceCopper = buyoutPriceCopper, bidPriceCopper = bidPriceCopper, availableQuantity = quantity }
end

local function AddPrice(items, itemKey, item)
  if not item then return end
  local existing = items[itemKey]
  if not existing then
    items[itemKey] = item
  else
    local previousUnitPrice = existing.unitPriceCopper
    existing.availableQuantity = existing.availableQuantity + item.availableQuantity
    if item.buyoutPriceCopper and (not existing.buyoutPriceCopper
        or item.buyoutPriceCopper < existing.buyoutPriceCopper) then
      existing.buyoutPriceCopper = item.buyoutPriceCopper
    end
    if item.bidPriceCopper and (not existing.bidPriceCopper or item.bidPriceCopper < existing.bidPriceCopper) then
      existing.bidPriceCopper = item.bidPriceCopper
    end
    existing.unitPriceCopper = math.min(existing.buyoutPriceCopper or math.huge, existing.bidPriceCopper or math.huge)
    if item.unitPriceCopper < previousUnitPrice then
      existing.itemLink = item.itemLink
      existing.itemID = item.itemID
    end
  end
end

local function CaptureEntries(entries, scanType, addKeys)
  if type(entries) ~= "table" then
    SetStatus("Export failed", "Auctionator did not provide scan data.", 0)
    return
  end
  exportInProgress = true
  if exportButton then exportButton:SetEnabled(false) end
  local items = {}
  local pending = 0
  local sourceLoopComplete = false
  local totalEntries = #entries
  local processedEntries = 0
  local updateInterval = math.max(1, math.floor(totalEntries / 100))

  SetStatus("Export in progress", "Reading Auctionator item keys: 0 / " .. tostring(totalEntries), 0)

  local function entryProcessed()
    processedEntries = processedEntries + 1
    if processedEntries == totalEntries or processedEntries % updateInterval == 0 then
      local progress = totalEntries > 0 and (processedEntries / totalEntries) * 80 or 80
      SetStatus("Export in progress",
        "Reading Auctionator item keys: " .. tostring(processedEntries) .. " / " .. tostring(totalEntries), progress)
    end
  end

  local function maybeFinish()
    if sourceLoopComplete and pending == 0 then
      BuildExport(items, scanType)
    end
  end

  for _, entry in ipairs(entries) do
    local itemID, itemLink, buyoutPrice, bidPrice, quantity
    local info = type(entry) == "table" and entry.replicateInfo or nil
    itemLink = type(entry) == "table" and entry.itemLink or nil
    if type(info) == "table" then
      itemID = tonumber(info[17]) or ItemIDFromLink(itemLink)
      quantity = tonumber(info[3]) or 0
      local buyout = tonumber(info[10]) or 0
      local bidAmount = tonumber(info[11]) or 0
      local minBid = tonumber(info[8]) or 0
      local minIncrement = tonumber(info[9]) or 0
      if quantity > 0 and buyout > 0 then buyoutPrice = math.ceil(buyout / quantity) end
      local nextBidTotal = bidAmount > 0 and (bidAmount + minIncrement) or minBid
      if quantity > 0 and nextBidTotal > 0 and (buyout <= 0 or nextBidTotal < buyout) then
        bidPrice = math.ceil(nextBidTotal / quantity)
      end
    end

    local item = MakeItem(itemID, itemLink, buyoutPrice, bidPrice, quantity)
    if item then
      pending = pending + 1
      addKeys(entry, item, function(keys)
        if type(keys) == "table" and keys[1] then
          AddPrice(items, keys[1], item)
        end
        pending = pending - 1
        entryProcessed()
        maybeFinish()
      end)
    else
      entryProcessed()
    end
  end

  sourceLoopComplete = true
  maybeFinish()
end

local function ItemIDFromDBKey(dbKey)
  if type(dbKey) ~= "string" then return nil end
  local itemID = dbKey:match("^gr:(%d+)") or dbKey:match("^g:(%d+)")
      or dbKey:match("^p:(%d+)") or dbKey:match("^(%d+)")
  return tonumber(itemID)
end

local function PrepareSavedScanExport(records, latestScanDay)
  if not latestScanDay then
    exportInProgress = false
    if exportButton then exportButton:SetEnabled(true) end
    SetStatus("No saved scan found", "Run a full Auctionator scan first.", 0)
    return
  end

  local candidates = {}
  local historyPointsByItemKey = {}
  for _, record in ipairs(records) do
    local itemID = ItemIDFromDBKey(record.itemKey)
    local quantity = tonumber(record.latest.available) or 0
    if itemID and quantity > 0 then
      table.insert(candidates, {
        itemKey = record.itemKey,
        itemID = itemID,
        unitPriceCopper = tonumber(record.itemData.m),
        buyoutPriceCopper = tonumber(record.itemData.m),
        availableQuantity = quantity,
      })
      historyPointsByItemKey[record.itemKey] = record.history
    end
  end

  if #candidates == 0 then
    exportInProgress = false
    if exportButton then exportButton:SetEnabled(true) end
    SetStatus("No exportable prices found", "The latest scan does not contain quantity data.", 0)
    return
  end

  local scanDate = ToDate(latestScanDay)
  SetStatus("Export saved scan", scanDate .. " – preparing " .. tostring(#candidates) .. " items.", 30)

  local items = {}
  local index = 1
  local batchSize = 250
  local ticker
  ticker = C_Timer.NewTicker(0.01, function()
    local ok, failure = pcall(function()
      local last = math.min(index + batchSize - 1, #candidates)
      for i = index, last do
        local candidate = candidates[i]
        items[candidate.itemKey] = {
          itemID = candidate.itemID,
          unitPriceCopper = candidate.unitPriceCopper,
          availableQuantity = candidate.availableQuantity,
        }
      end
      index = last + 1
      local processed = math.min(index - 1, #candidates)
      local progress = 30 + (processed / #candidates) * 50
      SetStatus("Export saved scan",
          scanDate .. " – " .. tostring(processed) .. " / " .. tostring(#candidates) .. " Items", progress)

      if index > #candidates then
        ticker:Cancel()
        local today = math.floor((time() - Auctionator.Constants.SCAN_DAY_0) / DAY_SECONDS)
        local completedAt = latestScanDay >= today and time()
            or ((latestScanDay + 1) * DAY_SECONDS + Auctionator.Constants.SCAN_DAY_0 - 1)
        BuildExport(items, "saved_database", latestScanDay, completedAt, historyPointsByItemKey)
      end
    end)
    if not ok then
      FailExport(ticker, failure)
    end
  end)
end

ExportExistingScan = function()
  if exportInProgress then
    SetStatus("Export already in progress", "Wait for the current export to finish.", statusFrame.progress:GetValue())
    return
  end
  if not Auctionator or not Auctionator.Database or not Auctionator.Database.db
      or type(Auctionator.Database.GetPriceHistory) ~= "function" then
    SetStatus("Auctionator database unavailable", "Check that Auctionator is loaded.", 0)
    return
  end

  local databaseItems = {}
  for itemKey, itemData in pairs(Auctionator.Database.db) do
    if type(itemData) == "table" and tonumber(itemData.m) and tonumber(itemData.m) > 0 then
      table.insert(databaseItems, { itemKey = itemKey, itemData = itemData })
    end
  end

  if #databaseItems == 0 then
    SetStatus("No saved scan found", "Run an Auctionator scan first.", 0)
    return
  end

  exportInProgress = true
  if exportButton then exportButton:SetEnabled(false) end
  local latestRecords = {}
  local latestScanDay
  local index = 1
  local batchSize = 100
  local ticker
  SetStatus("Analyzing saved scan",
      "Auctionator price history: 0 / " .. tostring(#databaseItems) .. " items", 0)
  ticker = C_Timer.NewTicker(0.01, function()
    local ok, failure = pcall(function()
      local last = math.min(index + batchSize - 1, #databaseItems)
      for i = index, last do
        local databaseItem = databaseItems[i]
        local history = Auctionator.Database:GetPriceHistory(databaseItem.itemKey)
        local latest = type(history) == "table" and history[1] or nil
        local latestDay = latest and tonumber(latest.rawDay)
        if latestDay then
          if not latestScanDay or latestDay > latestScanDay then
            latestScanDay = latestDay
            latestRecords = {}
          end
          if latestDay == latestScanDay then
            table.insert(latestRecords, {
              itemKey = databaseItem.itemKey,
              itemData = databaseItem.itemData,
              latest = latest,
              history = history,
            })
          end
        end
      end
      index = last + 1
      local processed = math.min(index - 1, #databaseItems)
      local progress = (processed / #databaseItems) * 30
      SetStatus("Analyzing saved scan",
          "Auctionator price history: " .. tostring(processed) .. " / " .. tostring(#databaseItems) .. " items",
          progress)

      if index > #databaseItems then
        ticker:Cancel()
        PrepareSavedScanExport(latestRecords, latestScanDay)
      end
    end)
    if not ok then
      FailExport(ticker, failure)
    end
  end)
end

local listener = {}
function listener.ReceiveEvent(_, eventName, scanData)
  local fullEvents = Auctionator.FullScan and Auctionator.FullScan.Events or {}

  if eventName == fullEvents.ScanStart then
    SetStatus("Auctionator scan in progress", "Waiting for scan progress …", 0)
  elseif eventName == fullEvents.ScanProgress then
    local progress = math.floor((tonumber(scanData) or 0) * 100)
    SetStatus("Auctionator scan in progress", tostring(progress) .. "% complete", progress)
  elseif eventName == fullEvents.ScanFailed then
    SetStatus("Auctionator scan failed", "Start the scan again.", 0)
  elseif eventName == fullEvents.ScanComplete then
    if not Auctionator.Utilities or type(Auctionator.Utilities.DBKeyFromLink) ~= "function" then
      SetStatus("Unsupported Auctionator version", "DBKeyFromLink is missing from this Auctionator version.", 0)
      return
    end
    SetStatus("Scan complete", "Preparing export …", 100)
    CaptureEntries(scanData, "replicate", function(entry, _item, callback)
      Auctionator.Utilities.DBKeyFromLink(entry.itemLink, callback)
    end)
  end
end

local frame = CreateFrame("Frame")
frame:RegisterEvent("PLAYER_LOGIN")
frame:SetScript("OnEvent", function(self, event)
  if event ~= "PLAYER_LOGIN" then return end
  self:UnregisterEvent("PLAYER_LOGIN")
  CreateStatusFrame()
  if not Auctionator or not Auctionator.EventBus then
    SetStatus("Auctionator not loaded", "Enable Auctionator and WoWFlipper in the AddOns menu.", 0)
    print("WoWFlipper Exporter: Auctionator is not available.")
    return
  end

  local events = {}
  if Auctionator.FullScan and Auctionator.FullScan.Events and Auctionator.FullScan.Events.ScanComplete then
    table.insert(events, Auctionator.FullScan.Events.ScanStart)
    table.insert(events, Auctionator.FullScan.Events.ScanProgress)
    table.insert(events, Auctionator.FullScan.Events.ScanComplete)
    table.insert(events, Auctionator.FullScan.Events.ScanFailed)
  end
  if #events == 0 then
    SetStatus("Unsupported Auctionator version", "Scan events were not found.", 0)
    print("WoWFlipper Exporter: this Auctionator build does not expose a full-scan completion event.")
    return
  end
  Auctionator.EventBus:Register(listener, events)
  print("WoWFlipper Exporter: listening for completed Auctionator full scans.")
end)

local professionCaptureFrame = CreateFrame("Frame")
professionCaptureFrame:RegisterEvent("TRADE_SKILL_SHOW")
professionCaptureFrame:RegisterEvent("TRADE_SKILL_LIST_UPDATE")
professionCaptureFrame:SetScript("OnEvent", function()
  professionCaptureGeneration = professionCaptureGeneration + 1
  local scheduledGeneration = professionCaptureGeneration
  C_Timer.After(0.5, function()
    if scheduledGeneration == professionCaptureGeneration then CaptureCurrentProfession() end
  end)
end)
