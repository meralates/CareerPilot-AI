import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs'
import CertificatesTab from '@/features/profile/CertificatesTab'
import EducationTab from '@/features/profile/EducationTab'
import ExperienceTab from '@/features/profile/ExperienceTab'
import LanguagesTab from '@/features/profile/LanguagesTab'
import OverviewTab from '@/features/profile/OverviewTab'
import PortfolioTab from '@/features/profile/PortfolioTab'
import ResumesTab from '@/features/profile/ResumesTab'

export default function ProfilePage() {
  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold text-foreground">My Profile</h1>
        <p className="text-sm text-muted-foreground">
          Manage your personal details, CV, portfolio and background.
        </p>
      </div>

      <Tabs defaultValue="overview">
        <TabsList>
          <TabsTrigger value="overview">Overview</TabsTrigger>
          <TabsTrigger value="education">Education</TabsTrigger>
          <TabsTrigger value="experience">Experience</TabsTrigger>
          <TabsTrigger value="certificates">Certificates</TabsTrigger>
          <TabsTrigger value="languages">Languages</TabsTrigger>
          <TabsTrigger value="portfolio">Portfolio</TabsTrigger>
          <TabsTrigger value="resumes">Resumes</TabsTrigger>
        </TabsList>
        <TabsContent value="overview">
          <OverviewTab />
        </TabsContent>
        <TabsContent value="education">
          <EducationTab />
        </TabsContent>
        <TabsContent value="experience">
          <ExperienceTab />
        </TabsContent>
        <TabsContent value="certificates">
          <CertificatesTab />
        </TabsContent>
        <TabsContent value="languages">
          <LanguagesTab />
        </TabsContent>
        <TabsContent value="portfolio">
          <PortfolioTab />
        </TabsContent>
        <TabsContent value="resumes">
          <ResumesTab />
        </TabsContent>
      </Tabs>
    </div>
  )
}
