param(
    [ValidateSet("public", "private")]
    [string]$Visibility = "public",
    [string]$Owner = "Zakii360",
    [string]$Repository = "LithioFactor",
    [string]$Description = "An Android home-screen launcher built with Kotlin and Jetpack Compose."
)

$ErrorActionPreference = "Stop"
$FullName = "$Owner/$Repository"
$ExpectedRemote = "https://github.com/$FullName.git"

if (-not (Get-Command git -ErrorAction SilentlyContinue)) {
    throw "Git is required. Install Git for Windows and reopen PowerShell."
}
if (-not (Get-Command gh -ErrorAction SilentlyContinue)) {
    throw "GitHub CLI is required. Install it from https://cli.github.com/ and reopen PowerShell."
}

gh auth status
if ($LASTEXITCODE -ne 0) {
    throw "Sign in first with: gh auth login"
}

if (-not (Test-Path (Join-Path (Get-Location) ".git"))) {
    git init -b main
    if ($LASTEXITCODE -ne 0) { throw "Could not initialize the local Git repository." }
}

git branch -M main
if ($LASTEXITCODE -ne 0) { throw "Could not set the local branch to main." }

$Remote = git remote get-url origin 2>$null
if ($LASTEXITCODE -eq 0 -and $Remote -and $Remote.Trim() -ne $ExpectedRemote -and $Remote.Trim() -ne "https://github.com/$FullName") {
    throw "The existing origin points to '$Remote', not '$ExpectedRemote'. Refusing to replace it."
}

if (-not $Remote) {
    git remote add origin $ExpectedRemote
    if ($LASTEXITCODE -ne 0) { throw "Could not add the GitHub origin remote." }
}

git add -A
if ($LASTEXITCODE -ne 0) { throw "Could not stage project files." }

git diff --cached --quiet
if ($LASTEXITCODE -eq 1) {
    git commit -m "Initial LithioFactor launcher source"
    if ($LASTEXITCODE -ne 0) { throw "Git commit failed. Configure user.name and user.email, then retry." }
} elseif ($LASTEXITCODE -gt 1) {
    throw "Could not inspect the staged changes."
}

# Create only when absent. Existing repositories are never overwritten or force-pushed.
gh repo view $FullName *> $null
$RepoExists = ($LASTEXITCODE -eq 0)
if (-not $RepoExists) {
    gh repo create $FullName "--$Visibility" --source . --remote origin --push --description $Description
    if ($LASTEXITCODE -ne 0) { throw "GitHub repository creation or initial push failed." }
} else {
    Write-Host "Repository $FullName already exists. Pushing to its main branch without force."
    git push --set-upstream origin main
    if ($LASTEXITCODE -ne 0) { throw "Push failed. The remote may contain unrelated commits; inspect it before retrying." }
}

Write-Host "Published: https://github.com/$FullName" -ForegroundColor Green
