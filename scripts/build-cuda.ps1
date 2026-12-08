$ErrorActionPreference = 'Stop'
Set-Location (Split-Path -Parent $PSScriptRoot)
if (-not (Get-Command cl.exe -ErrorAction SilentlyContinue)) { throw 'Run from x64 Native Tools Command Prompt via powershell.exe -NoProfile -File scripts/build-cuda.ps1' }
if (-not (Get-Command nvcc.exe -ErrorAction SilentlyContinue)) { throw 'nvcc not found' }
New-Item -ItemType Directory -Force native/cuda/build | Out-Null
& nvcc -std=c++17 -O2 -arch=sm_89 -o native/cuda/build/dsla_cuda.exe native/cuda/engine.cu
if ($LASTEXITCODE -ne 0) { throw 'CUDA compilation failed' }
Write-Host 'CUDA BUILD SUCCESS (sm_89)'
