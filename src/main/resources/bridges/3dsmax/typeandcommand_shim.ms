(
    try
    (
        local thisDir = getFilenamePath (getThisScriptFilename())
        local pyFile = thisDir + "typeandcommand_bridge.py"
        if doesFileExist pyFile do
        (
            python.ExecuteFile pyFile
        )
    )
    catch
    (
        format "Type & Command bridge startup error: %\n" (getCurrentException())
    )
)
