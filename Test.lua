local player = game.Players.LocalPlayer
local camera = workspace.CurrentCamera
local RunService = game:GetService("RunService")
local Players = game.Players

local aimbotEnabled = true
local wallCheck = true
local teamCheck = true

-- Простой GUI
local screenGui = Instance.new("ScreenGui")
screenGui.Parent = player:WaitForChild("PlayerGui")

local frame = Instance.new("Frame")
frame.Size = UDim2.new(0, 200, 0, 180)
frame.Position = UDim2.new(0.5, -100, 0.3, 0)
frame.BackgroundColor3 = Color3.fromRGB(30,30,30)
frame.BorderSizePixel = 0
frame.Parent = screenGui

local title = Instance.new("TextLabel")
title.Size = UDim2.new(1,0,0,30)
title.BackgroundColor3 = Color3.fromRGB(0,120,215)
title.Text = "Aimbot"
title.TextColor3 = Color3.new(1,1,1)
title.Parent = frame

local toggleBtn = Instance.new("TextButton")
toggleBtn.Size = UDim2.new(1,0,0,30)
toggleBtn.Position = UDim2.new(0,0,0,30)
toggleBtn.Text = "Aimbot: ON"
toggleBtn.BackgroundColor3 = Color3.fromRGB(0,170,0)
toggleBtn.Parent = frame

local wallBtn = Instance.new("TextButton")
wallBtn.Size = UDim2.new(1,0,0,30)
wallBtn.Position = UDim2.new(0,0,0,60)
wallBtn.Text = "Wall Check: ON"
wallBtn.BackgroundColor3 = Color3.fromRGB(0,170,0)
wallBtn.Parent = frame

local teamBtn = Instance.new("TextButton")
teamBtn.Size = UDim2.new(1,0,0,30)
teamBtn.Position = UDim2.new(0,0,0,90)
teamBtn.Text = "Team Check: ON"
teamBtn.BackgroundColor3 = Color3.fromRGB(0,170,0)
teamBtn.Parent = frame

local closeBtn = Instance.new("TextButton")
closeBtn.Size = UDim2.new(1,0,0,30)
closeBtn.Position = UDim2.new(0,0,0,120)
closeBtn.Text = "Свернуть"
closeBtn.BackgroundColor3 = Color3.fromRGB(200,50,50)
closeBtn.Parent = frame

-- Логика
local function isVisible(target)
    if not wallCheck then return true end
    local ray = Ray.new(camera.CFrame.Position, (target.Position - camera.CFrame.Position).Unit * 500)
    local hit = workspace:FindPartOnRayWithIgnoreList(ray, {player.Character})
    return hit and hit:IsDescendantOf(target.Parent)
end

local function getClosest()
    local closest, dist = nil, math.huge
    for _, p in ipairs(Players:GetPlayers()) do
        if p ~= player and p.Character and p.Character:FindFirstChild("HumanoidRootPart") and p.Character.Humanoid.Health > 0 then
            if teamCheck and p.Team == player.Team then continue end
            local root = p.Character.HumanoidRootPart
            if not isVisible(root) then continue end
            local d = (root.Position - camera.CFrame.Position).Magnitude
            if d < dist then
                dist = d
                closest = root
            end
        end
    end
    return closest
end

RunService.RenderStepped:Connect(function()
    if not aimbotEnabled then return end
    local target = getClosest()
    if target then
        camera.CFrame = CFrame.lookAt(camera.CFrame.Position, target.Position)
    end
end)

-- Кнопки
toggleBtn.MouseButton1Click:Connect(function()
    aimbotEnabled = not aimbotEnabled
    toggleBtn.Text = "Aimbot: " .. (aimbotEnabled and "ON" or "OFF")
    toggleBtn.BackgroundColor3 = aimbotEnabled and Color3.fromRGB(0,170,0) or Color3.fromRGB(170,0,0)
end)

wallBtn.MouseButton1Click:Connect(function()
    wallCheck = not wallCheck
    wallBtn.Text = "Wall Check: " .. (wallCheck and "ON" or "OFF")
    wallBtn.BackgroundColor3 = wallCheck and Color3.fromRGB(0,170,0) or Color3.fromRGB(170,0,0)
end)

teamBtn.MouseButton1Click:Connect(function()
    teamCheck = not teamCheck
    teamBtn.Text = "Team Check: " .. (teamCheck and "ON" or "OFF")
    teamBtn.BackgroundColor3 = teamCheck and Color3.fromRGB(0,170,0) or Color3.fromRGB(170,0,0)
end)

closeBtn.MouseButton1Click:Connect(function()
    frame.Visible = false
end)

-- Открыть обратно: зажать Insert или просто раскомментить
print("GUI создан. Нажми на 'Свернуть' чтобы скрыть.")
