package com.tesseract.texleaf.service;

import com.tesseract.texleaf.exception.TexleafException;
import com.tesseract.texleaf.model.entity.User;
import com.tesseract.texleaf.payload.response.GitResponses.BranchResponse;
import com.tesseract.texleaf.payload.response.GitResponses.CommitResponse;
import com.tesseract.texleaf.payload.response.GitResponses.GitStatusResponse;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.ListBranchCommand;
import org.eclipse.jgit.api.ResetCommand;
import org.eclipse.jgit.api.Status;
import org.eclipse.jgit.api.errors.EmptyCommitException;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.eclipse.jgit.diff.DiffFormatter;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectLoader;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.transport.CredentialsProvider;
import org.eclipse.jgit.transport.PushResult;
import org.eclipse.jgit.transport.RemoteRefUpdate;
import org.eclipse.jgit.transport.URIish;
import org.eclipse.jgit.transport.UsernamePasswordCredentialsProvider;
import org.eclipse.jgit.treewalk.TreeWalk;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * All git operations for project working trees, via JGit.
 * Every project directory is a git repository, initialised at creation time.
 */
@Service
public class GitService {

    public void init(Path dir) {
        try (Git ignored = Git.init().setDirectory(dir.toFile()).setInitialBranch("main").call()) {
            // .gitignore keeps compile output out of history
            Files.writeString(dir.resolve(".gitignore"), StorageService.OUTPUT_DIR + "/\n");
        } catch (GitAPIException | IOException e) {
            throw TexleafException.gitError(e.getMessage());
        }
    }

    public CommitResponse commitAll(Path dir, String message, User author) {
        try (Git git = Git.open(dir.toFile())) {
            git.add().addFilepattern(".").call();
            git.add().addFilepattern(".").setUpdate(true).call(); // stage deletions
            RevCommit commit = git.commit()
                    .setMessage(message == null || message.isBlank() ? "Update" : message)
                    .setAuthor(author.getUsername(), author.getEmail())
                    .setCommitter(author.getUsername(), author.getEmail())
                    .setAllowEmpty(false)
                    .call();
            return toResponse(commit);
        } catch (EmptyCommitException e) {
            throw TexleafException.nothingToCommit();
        } catch (GitAPIException | IOException e) {
            throw TexleafException.gitError(e.getMessage());
        }
    }

    public List<CommitResponse> log(Path dir, int limit) {
        try (Git git = Git.open(dir.toFile())) {
            if (git.getRepository().resolve("HEAD") == null) return List.of();
            List<CommitResponse> result = new ArrayList<>();
            for (RevCommit c : git.log().setMaxCount(limit).call()) {
                result.add(toResponse(c));
            }
            return result;
        } catch (GitAPIException | IOException e) {
            throw TexleafException.gitError(e.getMessage());
        }
    }

    public GitStatusResponse status(Path dir) {
        try (Git git = Git.open(dir.toFile())) {
            Status s = git.status().call();
            List<String> modified = new ArrayList<>(new TreeSet<>(s.getModified()));
            modified.addAll(new TreeSet<>(s.getChanged()));
            return new GitStatusResponse(
                    git.getRepository().getBranch(),
                    new ArrayList<>(new TreeSet<>(s.getAdded())),
                    modified,
                    new ArrayList<>(new TreeSet<>(s.getUntracked())),
                    new ArrayList<>(new TreeSet<>(s.getMissing())),
                    s.isClean());
        } catch (GitAPIException | IOException e) {
            throw TexleafException.gitError(e.getMessage());
        }
    }

    /** Unified diff of a commit against its first parent (or empty tree for the root commit). */
    public String diffOfCommit(Path dir, String sha) {
        try (Git git = Git.open(dir.toFile())) {
            Repository repo = git.getRepository();
            ObjectId commitId = resolve(repo, sha);
            try (RevWalk walk = new RevWalk(repo);
                 ByteArrayOutputStream out = new ByteArrayOutputStream();
                 DiffFormatter formatter = new DiffFormatter(out)) {
                RevCommit commit = walk.parseCommit(commitId);
                formatter.setRepository(repo);
                ObjectId parentTree = commit.getParentCount() > 0
                        ? walk.parseCommit(commit.getParent(0).getId()).getTree()
                        : null;
                formatter.format(parentTree, commit.getTree());
                return out.toString(StandardCharsets.UTF_8);
            }
        } catch (IOException e) {
            throw TexleafException.gitError(e.getMessage());
        }
    }

    /** Diff of the working tree against HEAD. */
    public String diffWorkingTree(Path dir) {
        try (Git git = Git.open(dir.toFile());
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            git.diff().setOutputStream(out).call();
            return out.toString(StandardCharsets.UTF_8);
        } catch (GitAPIException | IOException e) {
            throw TexleafException.gitError(e.getMessage());
        }
    }

    public String fileAtCommit(Path dir, String sha, String path) {
        try (Git git = Git.open(dir.toFile())) {
            Repository repo = git.getRepository();
            ObjectId commitId = resolve(repo, sha);
            try (RevWalk walk = new RevWalk(repo)) {
                RevCommit commit = walk.parseCommit(commitId);
                try (TreeWalk treeWalk = TreeWalk.forPath(repo, path, commit.getTree())) {
                    if (treeWalk == null) throw TexleafException.fileNotFound(path + " @ " + sha);
                    ObjectLoader loader = repo.open(treeWalk.getObjectId(0));
                    return new String(loader.getBytes(), StandardCharsets.UTF_8);
                }
            }
        } catch (IOException e) {
            throw TexleafException.gitError(e.getMessage());
        }
    }

    /** Restores a single file (or, with null path, the whole tree) to the given commit. */
    public void revert(Path dir, String sha, String path) {
        try (Git git = Git.open(dir.toFile())) {
            resolve(git.getRepository(), sha);
            if (path == null || path.isBlank()) {
                git.reset().setMode(ResetCommand.ResetType.HARD).setRef(sha).call();
                git.clean().setCleanDirectories(true).setForce(true).setPaths(Set.of()).call();
            } else {
                git.checkout().setStartPoint(sha).addPath(path).call();
            }
        } catch (GitAPIException | IOException e) {
            throw TexleafException.gitError(e.getMessage());
        }
    }

    public List<BranchResponse> branches(Path dir) {
        try (Git git = Git.open(dir.toFile())) {
            String current = git.getRepository().getBranch();
            List<BranchResponse> result = new ArrayList<>();
            for (Ref ref : git.branchList().setListMode(ListBranchCommand.ListMode.ALL).call()) {
                String name = Repository.shortenRefName(ref.getName());
                result.add(new BranchResponse(name, name.equals(current)));
            }
            if (result.isEmpty()) result.add(new BranchResponse(current, true));
            return result;
        } catch (GitAPIException | IOException e) {
            throw TexleafException.gitError(e.getMessage());
        }
    }

    public void createBranch(Path dir, String name, boolean checkout) {
        try (Git git = Git.open(dir.toFile())) {
            git.branchCreate().setName(name).call();
            if (checkout) git.checkout().setName(name).call();
        } catch (GitAPIException | IOException e) {
            throw TexleafException.gitError(e.getMessage());
        }
    }

    public void checkoutBranch(Path dir, String name) {
        try (Git git = Git.open(dir.toFile())) {
            git.checkout().setName(name).call();
        } catch (GitAPIException | IOException e) {
            throw TexleafException.gitError(e.getMessage());
        }
    }

    public void setRemote(Path dir, String url) {
        try (Git git = Git.open(dir.toFile())) {
            git.remoteSetUrl().setRemoteName("origin").setRemoteUri(new URIish(url)).call();
        } catch (GitAPIException | IOException e) {
            throw TexleafException.gitError(e.getMessage());
        } catch (URISyntaxException e) {
            throw TexleafException.invalidRemoteUrl(url);
        }
    }

    public String remoteUrl(Path dir) {
        try (Git git = Git.open(dir.toFile())) {
            return git.getRepository().getConfig().getString("remote", "origin", "url");
        } catch (IOException e) {
            throw TexleafException.gitError(e.getMessage());
        }
    }

    public String push(Path dir, String username, String password) {
        try (Git git = Git.open(dir.toFile())) {
            if (remoteUrl(dir) == null) throw TexleafException.noRemote();
            String branch = git.getRepository().getBranch();
            Iterable<PushResult> results = git.push()
                    .setRemote("origin")
                    .add(branch)
                    .setCredentialsProvider(credentials(username, password))
                    .call();
            StringBuilder sb = new StringBuilder();
            for (PushResult r : results) {
                for (RemoteRefUpdate update : r.getRemoteUpdates()) {
                    sb.append(update.getRemoteName()).append(": ").append(update.getStatus());
                    if (update.getMessage() != null) sb.append(" (").append(update.getMessage()).append(')');
                    sb.append('\n');
                }
            }
            return sb.toString().isBlank() ? "Pushed" : sb.toString();
        } catch (GitAPIException | IOException e) {
            throw TexleafException.gitError(e.getMessage());
        }
    }

    public String pull(Path dir, String username, String password) {
        try (Git git = Git.open(dir.toFile())) {
            if (remoteUrl(dir) == null) throw TexleafException.noRemote();
            var result = git.pull()
                    .setCredentialsProvider(credentials(username, password))
                    .call();
            return result.isSuccessful() ? "Pull successful" : "Pull finished with conflicts — check status";
        } catch (GitAPIException | IOException e) {
            throw TexleafException.gitError(e.getMessage());
        }
    }

    public void cloneInto(String url, Path dir, String username, String password) {
        try (Git ignored = Git.cloneRepository()
                .setURI(url)
                .setDirectory(dir.toFile())
                .setCredentialsProvider(credentials(username, password))
                .call()) {
            // cloned; handle closed by try-with-resources
        } catch (GitAPIException e) {
            throw TexleafException.gitError(e.getMessage());
        }
    }

    private CredentialsProvider credentials(String username, String password) {
        if (username == null || username.isBlank()) return null;
        return new UsernamePasswordCredentialsProvider(username, password == null ? "" : password);
    }

    private ObjectId resolve(Repository repo, String sha) throws IOException {
        ObjectId id = repo.resolve(sha);
        if (id == null) throw TexleafException.unknownRevision(sha);
        return id;
    }

    private CommitResponse toResponse(RevCommit c) {
        return new CommitResponse(
                c.getName(),
                c.getName().substring(0, 7),
                c.getFullMessage().strip(),
                c.getAuthorIdent().getName(),
                c.getAuthorIdent().getWhenAsInstant().toEpochMilli());
    }
}
