package consulo.dotnet.core.msbuild.impl.debug;

import consulo.annotation.access.RequiredReadAction;
import consulo.dotnet.debugger.DotNetDebuggerProvider;
import consulo.dotnet.debugger.DotNetDebuggerProviders;
import consulo.dotnet.module.extension.DotNetModuleLangExtension;
import consulo.execution.configuration.ModuleRunProfile;
import consulo.execution.configuration.RunProfile;
import consulo.execution.debug.XDebugSession;
import consulo.execution.debug.XSourcePosition;
import consulo.execution.debug.evaluation.XDebuggerEditorsProviderBase;
import consulo.language.Language;
import consulo.language.file.LanguageFileType;
import consulo.language.plain.PlainTextFileType;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiFile;
import consulo.language.psi.PsiFileFactory;
import consulo.language.psi.PsiManager;
import consulo.module.Module;
import consulo.project.Project;
import consulo.virtualFileSystem.VirtualFile;
import consulo.virtualFileSystem.fileType.FileType;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;

import java.util.Collection;
import java.util.List;

/**
 * @author VISTALL
 * @since 2025-01-03
 */
public class DotNetEditorsProvider2 extends XDebuggerEditorsProviderBase {
    private final XDebugSession mySession;
    private final LanguageFileType myLanguageFileType;

    public DotNetEditorsProvider2(@Nullable XDebugSession session, RunProfile runProfile) {
        mySession = session;
        myLanguageFileType = findLanguageFileType(runProfile);
    }

    @Nonnull
    private static LanguageFileType findLanguageFileType(RunProfile runProfile) {
        // like DotNetDebugContext: a run profile of other build systems (e.g. Bazel) knows its modules without being a module run configuration
        if (runProfile instanceof ModuleRunProfile moduleRunProfile) {
            Module[] modules = moduleRunProfile.getModules();
            for (Module module : modules) {
                DotNetModuleLangExtension extension = module.getExtension(DotNetModuleLangExtension.class);
                if (extension != null) {
                    return extension.getFileType();
                }
            }
        }
        return PlainTextFileType.INSTANCE;
    }

    @Override
    @RequiredReadAction
    protected PsiFile createExpressionCodeFragment(@Nonnull Project project, @Nonnull String text, @Nullable PsiElement context, boolean isPhysical) {
        if (context == null) {
            XDebugSession session = mySession;
            XSourcePosition currentPosition = session == null ? null : session.getCurrentPosition();
            if (currentPosition != null) {
                VirtualFile file = currentPosition.getFile();
                PsiFile psiFile = PsiManager.getInstance(project).findFile(file);
                if (psiFile != null) {
                    context = psiFile.findElementAt(currentPosition.getOffset());
                }
            }
        }

        DotNetDebuggerProvider debuggerProvider = context == null ? null : DotNetDebuggerProviders.findByPsiFile(context.getContainingFile());
        if (debuggerProvider == null) {
            debuggerProvider = DotNetDebuggerProvider.getProvider(myLanguageFileType.getLanguage().getID());
        }

        if (debuggerProvider == null) {
            return PsiFileFactory.getInstance(project).createFileFromText("test." + myLanguageFileType.getDefaultExtension(), myLanguageFileType, text);
        }

        return debuggerProvider.createExpressionCodeFragment(project, context, text, isPhysical);
    }

    @Override
    @Nonnull
    @RequiredReadAction
    public Collection<Language> getSupportedLanguages(@Nonnull Project project, @Nullable XSourcePosition sourcePosition) {
        if (sourcePosition == null) {
            return List.of(myLanguageFileType.getLanguage());
        }

        DotNetDebuggerProvider provider = DotNetDebuggerProviders.findByVirtualFile(project, sourcePosition.getFile());
        if (provider == null) {
            return List.of(myLanguageFileType.getLanguage());
        }
        Language language = Language.findLanguageByID(provider.getEditorLanguageId());
        return language == null ? List.of(myLanguageFileType.getLanguage()) : List.of(language);
    }

    @Nonnull
    @Override
    public FileType getFileType() {
        return myLanguageFileType;
    }
}
