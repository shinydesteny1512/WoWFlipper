dofile("wow-addon/WoWFlipper/ExportTransform.lua")
dofile("wow-addon/WoWFlipper/Compatibility.lua")
dofile("wow-addon/WoWFlipper/UIState.lua")
local Transform = WoWFlipperExportTransform
local Compatibility = WoWFlipperCompatibility
local UIState = WoWFlipperUIState
local fixture = dofile("wow-addon/WoWFlipper/tests/fixtures/AuctionatorScanFixture.lua")

local function equal(actual, expected, message)
  assert(actual == expected, (message or "values differ") .. ": expected "
      .. tostring(expected) .. ", got " .. tostring(actual))
end

local function testAuctionatorScanTransformation()
  local items = {}
  local accepted = 0
  for index, entry in ipairs(fixture.entries) do
    local item = Transform.FromAuctionatorEntry(entry)
    if item then
      accepted = accepted + 1
      Transform.AddPrice(items, fixture.variantKeys[index][1], item)
    end
  end

  equal(accepted, 4, "exportable fixture entry count")
  equal(items["160001"].availableQuantity, 7, "aggregated base-key quantity")
  equal(items["160001"].buyoutPriceCopper, 1667, "lowest per-item buyout")
  equal(items["160001"].bidPriceCopper, 200, "lowest next-bid price")
  equal(items["160001"].unitPriceCopper, 200, "lowest eligible unit price")
  equal(items["gr:160001:7"].availableQuantity, 2, "variant key kept separate")
  equal(items["gr:160001:7"].itemID, 160001, "variant item ID")
  equal(items["gr:160001:7"].buyoutPriceLevels["4500"].quantity, 2,
      "buyout quantity retained at its unit price")
  equal(items["gr:160001:7"].buyoutPriceLevels["4500"].totalBuyoutPriceCopper, 9000,
      "total buyout retained at its unit price")
  equal(items["p:160003"].unitPriceCopper, 1250, "bid-only unit price")
  equal(items["p:160003"].buyoutPriceLevels, nil, "bid-only listing has no buyout level")

  local fullScanExport = { items = { { buyoutPriceLevels = { ["4500"] = { quantity = 2 } } } } }
  assert(Transform.ShouldPreserveListingPriceExport(fullScanExport, "saved_database"))
  assert(not Transform.ShouldPreserveListingPriceExport(fullScanExport, "replicate"))
  assert(not Transform.ShouldPreserveListingPriceExport({ items = { { buyoutPriceLevels = {} } } }, "saved_database"))

  local samePriceItems = {}
  Transform.AddPrice(samePriceItems, "same", Transform.MakeItem(160010, nil, 100, nil, 2, 200))
  Transform.AddPrice(samePriceItems, "same", Transform.MakeItem(160010, nil, 100, nil, 3, 300))
  equal(samePriceItems.same.buyoutPriceLevels["100"].quantity, 5,
      "same-price listings aggregate their quantities")
  equal(samePriceItems.same.buyoutPriceLevels["100"].totalBuyoutPriceCopper, 500,
      "same-price listings aggregate their total buyout")
end

local function testWindowPositionPersistence()
  local state = {}
  assert(UIState.SavePosition(state, 450, 270, 900, 600))
  equal(state.position.x, 0.5, "saved horizontal position is resolution independent")
  equal(state.position.y, 0.45, "saved vertical position is resolution independent")

  local x, y = UIState.Position(state, 1800, 1200, 300, 164)
  equal(x, 900, "restored horizontal position scales with resolution")
  equal(y, 540, "restored vertical position scales with resolution")

  state.position = { x = 1, y = 0 }
  x, y = UIState.Position(state, 1000, 600, 300, 164)
  equal(x, 850, "restored window stays within horizontal screen bounds")
  equal(y, 82, "restored window stays within vertical screen bounds")

  local noPositionX, noPositionY = UIState.Position({}, 1000, 600, 300, 164)
  equal(noPositionX, nil, "missing saved position uses default placement")
  equal(noPositionY, nil, "missing saved position uses default placement")
end

local function testSavedScanAndHistoryTransformation()
  local candidates, historyByKey = Transform.PrepareSavedScanRecords(fixture.savedRecords)
  equal(#candidates, 2, "valid saved scan candidate count")
  equal(candidates[1].itemKey, "g:160004:620", "variant saved key is preserved")
  equal(candidates[1].unitPriceCopper, 2500, "saved scan price")
  equal(historyByKey["p:160005"][1].minSeen, 280, "saved history follows item key")
  equal(Transform.ItemIDFromDatabaseKey("gr:160007:8"), 160007, "legacy variant key item ID")
  equal(Transform.ItemIDFromDatabaseKey("g:160008:620"), 160008, "modern variant key item ID")
  equal(Transform.ItemIDFromDatabaseKey("p:160009"), 160009, "pet key item ID")
  equal(Transform.ItemIDFromDatabaseKey("invalid"), nil, "invalid database key")

  local history = Transform.HistoryFor(20000, fixture.history, function(day)
    return "day-" .. tostring(day)
  end)
  equal(#history, 1, "history limited to the seven complete days before scan")
  equal(history[1].day, "day-19993", "history day formatted by injected API")
  equal(history[1].availableQuantity, 0, "missing history quantity defaults to zero")
end

local function testAuctionatorCompatibilityCapabilities()
  local registeredEvents
  local listenerAdapter
  local fakeAuctionator = {
    EventBus = {
      Register = function(_, listener, events)
        listenerAdapter = listener
        registeredEvents = events
      end,
    },
    FullScan = { Events = {
      ScanStart = "replicate_scan_start",
      ScanProgress = "replicate_scan_progress",
      ScanComplete = "replicate_scan_complete",
      ScanFailed = "replicate_scan_failed",
    } },
    IncrementalScan = { Events = {
      ScanStart = "full_incremental_scan_start",
      ScanProgress = "full_incremental_scan_progress",
      ScanComplete = "full_incremental_scan_complete",
      ScanFailed = "full_incremental_scan_failed",
    } },
    Database = { db = {}, GetPriceHistory = function() return {} end },
    Constants = { SCAN_DAY_0 = 0 },
    Utilities = { DBKeyFromLink = function(_, callback) callback({ "gr:160001:7", "160001" }) end },
  }

  local report = Compatibility.Inspect(fakeAuctionator)
  assert(report.canListenForScans)
  assert(report.canResolveItemKeys)
  assert(report.canExportSavedScans)
  local receivedKind
  local registered, failure = Compatibility.RegisterScanListener(function(kind)
    receivedKind = kind
  end, fakeAuctionator)
  assert(registered, failure)
  equal(#registeredEvents, 8, "replicate and summary scan events registered")
  listenerAdapter:ReceiveEvent("replicate_scan_complete", {})
  equal(receivedKind, "complete", "Auctionator event normalized")
  listenerAdapter:ReceiveEvent("full_incremental_scan_complete", {})
  equal(receivedKind, "summary_complete", "summary mode event normalized")

  local keys
  Compatibility.ResolveItemKeys("item:160001::::::::", function(value) keys = value end, fakeAuctionator)
  equal(keys[1], "gr:160001:7", "variant key remains first")

  fakeAuctionator.Utilities.DBKeyFromLink = nil
  report = Compatibility.Inspect(fakeAuctionator)
  assert(report.canListenForScans)
  assert(not report.canResolveItemKeys)
  assert(Compatibility.DescribeMissing(report.missingScanCapabilities):find("DBKeyFromLink", 1, true))

  fakeAuctionator.FullScan.Events.ScanComplete = nil
  report = Compatibility.Inspect(fakeAuctionator)
  assert(not report.canListenForScans)
  assert(Compatibility.DescribeMissing(report.missingScanCapabilities):find("ScanComplete", 1, true))
end

testAuctionatorScanTransformation()
testWindowPositionPersistence()
testSavedScanAndHistoryTransformation()
testAuctionatorCompatibilityCapabilities()
print("WoWFlipper exporter transformation tests passed.")
