WOWFLIPPER_EXPORT = WOWFLIPPER_EXPORT or nil
WOWFLIPPER_STATE = WOWFLIPPER_STATE or { sequence = 0 }

local DAY_SECONDS = 86400
local EXPORT_BATCH_SIZE = 200
local Compatibility = WoWFlipperCompatibility
local Transform = WoWFlipperExportTransform
local UIState = WoWFlipperUIState
local addonMetadata = C_AddOns and C_AddOns.GetAddOnMetadata
if type(addonMetadata) ~= "function" then
  -- TODO: Remove the legacy metadata fallback when all supported clients expose C_AddOns.
  addonMetadata = GetAddOnMetadata
end
local addonVersion = type(addonMetadata) == "function" and addonMetadata("WoWFlipper", "Version") or "unknown"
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

local function SaveStatusFramePosition(panel)
  if not panel or not UIState or type(WOWFLIPPER_STATE) ~= "table" then return end
  local centerX, centerY = panel:GetCenter()
  UIState.SavePosition(WOWFLIPPER_STATE, centerX, centerY, UIParent:GetWidth(), UIParent:GetHeight())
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
  panel:SetClampedToScreen(true)
  local savedX, savedY = UIState.Position(WOWFLIPPER_STATE,
      UIParent:GetWidth(), UIParent:GetHeight(), panel:GetWidth(), panel:GetHeight())
  if savedX and savedY then
    panel:SetPoint("CENTER", UIParent, "BOTTOMLEFT", savedX, savedY)
  else
    panel:SetPoint("CENTER", UIParent, "CENTER", 0, -180)
  end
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
  panel:SetScript("OnDragStop", function(self)
    self:StopMovingOrSizing()
    SaveStatusFramePosition(self)
  end)
  panel:SetScript("OnHide", SaveStatusFramePosition)

  panel.title = panel:CreateFontString(nil, "OVERLAY", "GameFontNormalLarge")
  panel.title:SetPoint("TOPLEFT", panel, "TOPLEFT", 14, -12)
  panel.title:SetText("WoWFlipper")

  panel.version = panel:CreateFontString(nil, "OVERLAY", "GameFontDisableSmall")
  panel.version:SetPoint("TOPRIGHT", panel, "TOPRIGHT", -32, -15)
  panel.version:SetText("v" .. tostring(addonVersion))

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
  exportButton:SetText("Export saved data (no listings)")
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
  SetStatus("Waiting for Auctionator scan",
      "For listing prices, enable Auctionator's alternate slower scan mode in Settings > Advanced.", 0)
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
  local suffix = tonumber(suffixIndex) and Compatibility.GetSuffixLabel(tonumber(suffixIndex))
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
  local timestamp = dayNumber * DAY_SECONDS + (Compatibility.GetScanDayStart() or 0)
  return date("!%Y-%m-%d", timestamp)
end

local function HistoryFor(itemKey, scanDay, points)
  if points == nil then
    points = Compatibility.GetPriceHistory(itemKey)
  end
  return Transform.HistoryFor(scanDay, points, ToDate)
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

local function CopyBuyoutPriceLevels(levelsByPrice)
  if type(levelsByPrice) ~= "table" then return nil end
  local levels = {}
  for _, level in pairs(levelsByPrice) do
    table.insert(levels, level)
  end
  table.sort(levels, function(left, right)
    return left.unitBuyoutPriceCopper < right.unitBuyoutPriceCopper
  end)
  return levels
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
  local scanDay = exportDay or math.floor((scanTimestamp - (Compatibility.GetScanDayStart() or 0)) / DAY_SECONDS)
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
    if scanType == "saved_database" then
      SetStatus("Saved data exported", tostring(#outputItems)
          .. " items saved. This export has no individual listings. Type /reload to save.", 100)
      Compatibility.Notify("WoWFlipper: aggregate prices saved. Run a full Auctionator scan and wait "
          .. "for WoWFlipper to finish exporting listing prices.")
    else
      SetStatus("Export complete", tostring(#outputItems) .. " items saved. Type /reload to save the export.", 100)
      Compatibility.Notify("WoWFlipper: saved " .. tostring(#outputItems)
          .. " items. Reload or exit WoW to sync.")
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
            buyoutPriceLevels = CopyBuyoutPriceLevels(item.buyoutPriceLevels),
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
  local keyResolutionFailure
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
      if keyResolutionFailure then
        FailExport(nil, keyResolutionFailure)
      else
        BuildExport(items, scanType)
      end
    end
  end

  for _, entry in ipairs(entries) do
    local item = Transform.FromAuctionatorEntry(entry)
    if item then
      pending = pending + 1
      addKeys(entry, item, function(keys, failure)
        local resolvedKeys = keys
        if type(keys) == "string" then
          resolvedKeys = { keys }
        end
        if failure then
          keyResolutionFailure = keyResolutionFailure or failure
        elseif type(resolvedKeys) == "table" and resolvedKeys[1] then
          Transform.AddPrice(items, resolvedKeys[1], item)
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

local function PrepareSavedScanExport(records, latestScanDay)
  if Transform.ShouldPreserveListingPriceExport(WOWFLIPPER_EXPORT, "saved_database") then
    exportInProgress = false
    if exportButton then exportButton:SetEnabled(true) end
    SetStatus("Full-scan export preserved",
        "Saved scan data has no individual listings. Sync the full-scan export or run another full scan.", 100)
    Compatibility.Notify("WoWFlipper: kept the full-scan export with listing prices. "
        .. "Saved scan data has no individual listings.")
    return
  end

  if not latestScanDay then
    exportInProgress = false
    if exportButton then exportButton:SetEnabled(true) end
    SetStatus("No saved scan found", "Run a full Auctionator scan first.", 0)
    return
  end

  local candidates, historyPointsByItemKey = Transform.PrepareSavedScanRecords(records)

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
        local today = math.floor((time() - (Compatibility.GetScanDayStart() or 0)) / DAY_SECONDS)
        local completedAt = latestScanDay >= today and time()
            or ((latestScanDay + 1) * DAY_SECONDS + (Compatibility.GetScanDayStart() or 0) - 1)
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
  local auctionatorItems, databaseFailure = Compatibility.GetDatabaseItems()
  if not auctionatorItems then
    SetStatus("Auctionator database unavailable", databaseFailure, 0)
    return
  end

  local databaseItems = {}
  for itemKey, itemData in pairs(auctionatorItems) do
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
        local history = Compatibility.GetPriceHistory(databaseItem.itemKey)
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

local function ReceiveScanEvent(eventKind, scanData)
  if eventKind == "summary_start" then
    SetStatus("Auctionator summary scan in progress", "This scan mode collects aggregate prices only.", 0)
  elseif eventKind == "summary_progress" then
    local progress = math.floor((tonumber(scanData) or 0) * 100)
    SetStatus("Auctionator summary scan in progress", tostring(progress) .. "% complete", progress)
  elseif eventKind == "summary_complete" then
    SetStatus("Summary scan complete",
        "In Auctionator Settings > Advanced, enable 'Use alternate slower scan mode by default'.", 100)
    Compatibility.Notify("WoWFlipper: summary mode has no listing prices. Enable "
        .. "'Use alternate slower scan mode by default', then rescan.")
  elseif eventKind == "summary_failed" then
    SetStatus("Auctionator summary scan failed", "Start the scan again.", 0)
  elseif eventKind == "start" then
    SetStatus("Auctionator scan in progress", "Waiting for scan progress …", 0)
  elseif eventKind == "progress" then
    local progress = math.floor((tonumber(scanData) or 0) * 100)
    SetStatus("Auctionator scan in progress", tostring(progress) .. "% complete", progress)
  elseif eventKind == "failed" then
    SetStatus("Auctionator scan failed", "Start the scan again.", 0)
  elseif eventKind == "complete" then
    local report = Compatibility.Inspect(Auctionator)
    if not report.canExportCompletedScans then
      SetStatus("Unsupported Auctionator version",
          Compatibility.DescribeMissing(report.missingScanCapabilities), 0)
      return
    end
    SetStatus("Scan complete", "Preparing export …", 100)
    CaptureEntries(scanData, "replicate", function(entry, _item, callback)
      Compatibility.ResolveItemKeys(entry.itemLink, callback)
    end)
  end
end

local frame = CreateFrame("Frame")
frame:RegisterEvent("PLAYER_LOGIN")
frame:SetScript("OnEvent", function(self, event)
  if event ~= "PLAYER_LOGIN" then return end
  self:UnregisterEvent("PLAYER_LOGIN")
  CreateStatusFrame()
  local report = Compatibility.Inspect(Auctionator)
  if not report.canListenForScans then
    local failure = Compatibility.DescribeMissing(report.missingScanCapabilities)
    SetStatus("Unsupported Auctionator version", failure, 0)
    print("WoWFlipper Exporter: " .. failure)
    return
  end

  local registered, failure = Compatibility.RegisterScanListener(ReceiveScanEvent, Auctionator)
  if not registered then
    SetStatus("Unsupported Auctionator version", failure, 0)
    print("WoWFlipper Exporter: " .. failure)
    return
  end

  if not report.canExportCompletedScans then
    SetStatus("Partial Auctionator support", "Full-scan export is unavailable: "
        .. Compatibility.DescribeMissing(report.missingScanCapabilities), 0)
    print("WoWFlipper Exporter: full-scan item-key support is unavailable.")
  elseif not report.canExportSavedScans then
    SetStatus("Saved scan export unavailable", Compatibility.DescribeMissing(report.missingSavedScanCapabilities), 0)
  else
    SetStatus("Waiting for Auctionator scan",
        "For listing prices, enable Auctionator's alternate slower scan mode in Settings > Advanced.", 0)
  end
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
