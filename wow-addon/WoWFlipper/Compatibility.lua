WoWFlipperCompatibility = {}

local Compatibility = WoWFlipperCompatibility

local EVENT_CAPABILITIES = {
  { field = "ScanStart", kind = "start", required = true },
  { field = "ScanProgress", kind = "progress" },
  { field = "ScanComplete", kind = "complete", required = true },
  { field = "ScanFailed", kind = "failed" },
}

local SUMMARY_SCAN_EVENT_CAPABILITIES = {
  { field = "ScanStart", kind = "summary_start" },
  { field = "ScanProgress", kind = "summary_progress" },
  { field = "ScanComplete", kind = "summary_complete" },
  { field = "ScanFailed", kind = "summary_failed" },
}

local function IsFunction(parent, key)
  return type(parent) == "table" and type(parent[key]) == "function"
end

function Compatibility.Inspect(auctionator)
  local report = {
    canListenForScans = false,
    canExportCompletedScans = false,
    canResolveItemKeys = false,
    canExportSavedScans = false,
    scanEvents = {},
    eventKinds = {},
    missingScanCapabilities = {},
    missingSavedScanCapabilities = {},
  }

  if type(auctionator) ~= "table" then
    table.insert(report.missingScanCapabilities, "Auctionator namespace")
    table.insert(report.missingSavedScanCapabilities, "Auctionator namespace")
    return report
  end

  local eventBus = auctionator.EventBus
  if not IsFunction(eventBus, "Register") then
    table.insert(report.missingScanCapabilities, "EventBus:Register")
  end

  local events = type(auctionator.FullScan) == "table" and auctionator.FullScan.Events or nil
  if type(events) ~= "table" then
    table.insert(report.missingScanCapabilities, "FullScan.Events")
  else
    for _, capability in ipairs(EVENT_CAPABILITIES) do
      local eventName = events[capability.field]
      if type(eventName) == "string" and eventName ~= "" then
        table.insert(report.scanEvents, eventName)
        report.eventKinds[eventName] = capability.kind
      elseif capability.required then
        table.insert(report.missingScanCapabilities, "FullScan.Events." .. capability.field)
      end
    end
  end

  local summaryEvents = type(auctionator.IncrementalScan) == "table"
      and auctionator.IncrementalScan.Events or nil
  if type(summaryEvents) == "table" then
    for _, capability in ipairs(SUMMARY_SCAN_EVENT_CAPABILITIES) do
      local eventName = summaryEvents[capability.field]
      if type(eventName) == "string" and eventName ~= "" then
        table.insert(report.scanEvents, eventName)
        report.eventKinds[eventName] = capability.kind
      end
    end
  end
  report.canListenForScans = #report.missingScanCapabilities == 0

  local database = auctionator.Database
  if type(database) ~= "table" or type(database.db) ~= "table" then
    table.insert(report.missingSavedScanCapabilities, "Database.db")
  end
  if not IsFunction(database, "GetPriceHistory") then
    table.insert(report.missingSavedScanCapabilities, "Database:GetPriceHistory")
  end
  if type(auctionator.Constants) ~= "table" or type(auctionator.Constants.SCAN_DAY_0) ~= "number" then
    table.insert(report.missingSavedScanCapabilities, "Constants.SCAN_DAY_0")
  end
  report.canExportSavedScans = #report.missingSavedScanCapabilities == 0

  local utilities = auctionator.Utilities
  report.canResolveItemKeys = IsFunction(utilities, "DBKeyFromLink")
  if not report.canResolveItemKeys then
    table.insert(report.missingScanCapabilities, "Utilities.DBKeyFromLink")
  end

  if type(auctionator.Constants) ~= "table" or type(auctionator.Constants.SCAN_DAY_0) ~= "number" then
    table.insert(report.missingScanCapabilities, "Constants.SCAN_DAY_0")
  end
  report.canExportCompletedScans = report.canListenForScans
      and report.canResolveItemKeys and Compatibility.GetScanDayStart(auctionator) ~= nil

  return report
end

function Compatibility.DescribeMissing(capabilities)
  if type(capabilities) ~= "table" or #capabilities == 0 then return "" end
  return "Unsupported Auctionator capabilities: " .. table.concat(capabilities, ", ")
end

function Compatibility.RegisterScanListener(listener, auctionator)
  auctionator = auctionator or Auctionator
  local report = Compatibility.Inspect(auctionator)
  if not report.canListenForScans then
    return false, Compatibility.DescribeMissing(report.missingScanCapabilities)
  end

  local adapter = {}
  function adapter.ReceiveEvent(_, eventName, eventData)
    local eventKind = report.eventKinds[eventName]
    if eventKind then listener(eventKind, eventData) end
  end

  local ok, failure = pcall(auctionator.EventBus.Register, auctionator.EventBus, adapter, report.scanEvents)
  if not ok then
    return false, "EventBus:Register failed: " .. tostring(failure)
  end
  return true
end

function Compatibility.ResolveItemKeys(itemLink, callback, auctionator)
  auctionator = auctionator or Auctionator
  local utilities = type(auctionator) == "table" and auctionator.Utilities or nil
  if not IsFunction(utilities, "DBKeyFromLink") then
    callback({}, "Utilities.DBKeyFromLink is unavailable")
    return
  end

  local callbackCalled = false
  local ok, failure = pcall(utilities.DBKeyFromLink, itemLink, function(keys)
    if callbackCalled then return end
    callbackCalled = true
    if type(keys) ~= "table" then
      callback({}, "DBKeyFromLink returned an invalid item-key list")
      return
    end
    callback(keys)
  end)
  if not ok and not callbackCalled then
    callback({}, "DBKeyFromLink failed: " .. tostring(failure))
  elseif not ok then
    error(failure, 0)
  end
end

function Compatibility.GetDatabaseItems(auctionator)
  auctionator = auctionator or Auctionator
  local database = type(auctionator) == "table" and auctionator.Database or nil
  if type(database) ~= "table" or type(database.db) ~= "table" then
    return nil, "Database.db is unavailable"
  end
  if type(database.GetPriceHistory) ~= "function" then
    return nil, "Database:GetPriceHistory is unavailable"
  end
  if Compatibility.GetScanDayStart(auctionator) == nil then
    return nil, "Constants.SCAN_DAY_0 is unavailable"
  end
  return database.db
end

function Compatibility.GetPriceHistory(itemKey, auctionator)
  auctionator = auctionator or Auctionator
  local database = type(auctionator) == "table" and auctionator.Database or nil
  if not IsFunction(database, "GetPriceHistory") then
    return nil, "Database:GetPriceHistory is unavailable"
  end
  return database:GetPriceHistory(itemKey)
end

function Compatibility.GetScanDayStart(auctionator)
  auctionator = auctionator or Auctionator
  local constants = type(auctionator) == "table" and auctionator.Constants or nil
  if type(constants) ~= "table" or type(constants.SCAN_DAY_0) ~= "number" then
    return nil
  end
  return constants.SCAN_DAY_0
end

function Compatibility.GetSuffixLabel(index, auctionator)
  auctionator = auctionator or Auctionator
  local utilities = type(auctionator) == "table" and auctionator.Utilities or nil
  local labels = type(utilities) == "table" and utilities.SuffixLabels or nil
  return type(labels) == "table" and labels[index] or nil
end

function Compatibility.Notify(message, auctionator)
  auctionator = auctionator or Auctionator
  local utilities = type(auctionator) == "table" and auctionator.Utilities or nil
  if IsFunction(utilities, "Message") then
    utilities.Message(message)
    return true
  end
  return false
end
